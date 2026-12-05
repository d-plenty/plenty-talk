package org.plentysoftware.talk.texting

import org.plentysoftware.ui.ask
import org.plentysoftware.ui.choose
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import org.plentysoftware.settings.SettingsPage
import org.plentysoftware.settings.SettingsRow
import org.plentysoftware.settings.SettingsSection
import kotlinx.serialization.json.Json
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.activities.ArchivedConversationsActivity
import org.fossify.messages.activities.RecycleBinConversationsActivity
import org.fossify.messages.activities.ThreadActivity
import org.fossify.messages.dialogs.ExportMessagesDialog
import org.fossify.messages.extensions.conversationsDB
import org.fossify.messages.extensions.emptyMessagesRecycleBin
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.helpers.FILE_SIZE_100_KB
import org.fossify.messages.helpers.FILE_SIZE_1_MB
import org.fossify.messages.helpers.FILE_SIZE_200_KB
import org.fossify.messages.helpers.FILE_SIZE_2_MB
import org.fossify.messages.helpers.FILE_SIZE_300_KB
import org.fossify.messages.helpers.FILE_SIZE_600_KB
import org.fossify.messages.helpers.FILE_SIZE_NONE
import org.fossify.messages.helpers.LOCK_SCREEN_NOTHING
import org.fossify.messages.helpers.LOCK_SCREEN_SENDER
import org.fossify.messages.helpers.LOCK_SCREEN_SENDER_MESSAGE
import org.fossify.messages.helpers.MessagesImporter
import org.fossify.messages.helpers.MessagesReader
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.THREAD_TITLE
import org.fossify.messages.models.MessagesBackup
import org.fossify.messages.views.ConversationsView
import org.fossify.phone.R
import org.fossify.messages.plenty.MessageExtras
import org.plentysoftware.ui.showPlenty
import org.fossify.phone.activities.SimpleActivity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.fossify.messages.extensions.config as messagesConfig

/** Plenty Talk's texting: Fossify Messages, reached from the code Talk shares with Plenty Phone. */
object Texting {
    const val available = true
    val tabLayout get() = org.fossify.messages.R.layout.messages_view_conversations
    const val MESSAGES_PAGE = "messages"

    private var binCount = 0
    private var exportDialog: ExportMessagesDialog? = null

    fun tab(view: View?): TextingTab? {
        val conversations = view?.findViewById<ConversationsView>(org.fossify.messages.R.id.conversations_view) ?: return null
        return object : TextingTab {
            override val view: View = conversations
            override var onUnreadCountChanged: ((Int) -> Unit)?
                get() = conversations.onUnreadCountChanged
                set(value) {
                    conversations.onUnreadCountChanged = value
                }

            override fun start() = conversations.start()
            override fun onResume() = conversations.onResume()
            override fun onPause() = conversations.onPause()
            override fun onDestroy() = conversations.onDestroy()
            override fun onActivityResult(requestCode: Int, resultCode: Int) = conversations.onActivityResult(requestCode, resultCode)
            override fun finishActMode() = conversations.finishActMode()
            override fun onSearchQueryChanged(text: String) = conversations.onSearchQueryChanged(text)
            override fun onSearchClosed() = conversations.onSearchClosed()
        }
    }

    /** Called when the tab's view is made, so it can draw itself. */
    fun setupTab(activity: SimpleActivity, view: View) {
        (view as? ConversationsView)?.setupView(activity)
    }

    fun conversations(context: Context): List<HomeText> = try {
        context.conversationsDB.getNonArchived().map {
            HomeText(it.threadId, it.title, it.snippet, it.date * 1000L, it.read, it.photoUri)
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun openThread(activity: Activity, threadId: Long, title: String) {
        activity.startActivity(Intent(activity, ThreadActivity::class.java).putExtra(THREAD_ID, threadId).putExtra(THREAD_TITLE, title))
    }

    /** A conversation with [number] (opens this app's own new-message screen). */
    fun textNumber(activity: Activity, number: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))).setPackage(activity.packageName))
        } catch (_: Exception) {
        }
    }

    fun openArchived(activity: Activity) = activity.startActivity(Intent(activity, ArchivedConversationsActivity::class.java))
    fun openRecycleBin(activity: Activity) = activity.startActivity(Intent(activity, RecycleBinConversationsActivity::class.java))
    fun archiveAvailable(context: Context) = context.messagesConfig.isArchiveAvailable
    fun recycleBinOn(context: Context) = context.messagesConfig.useRecycleBin

    /** All texts and picture messages as Fossify Messages exports them (texts.json in a backup). */
    fun backupTexts(context: Context): ByteArray? {
        var texts: List<MessagesBackup> = emptyList()
        val got = CountDownLatch(1)
        MessagesReader(context).getMessagesToExport(getSms = true, getMms = true) {
            texts = it
            got.countDown()
        }
        got.await(5, TimeUnit.MINUTES)
        return Json { encodeDefaults = true }.encodeToString(texts).toByteArray()
    }

    // ------------------------------------------------------------------ settings

    fun refreshCounts(context: Context) {
        binCount = try {
            context.messagesDB.getArchivedCount()
        } catch (_: Exception) {
            0
        }
    }

    fun mainRows(activity: SimpleActivity): List<SettingsRow> = listOf(
        SettingsRow.Page(activity.getString(R.string.ts_messages), org.fossify.commons.R.drawable.plenty_ic_message, MESSAGES_PAGE),
    )

    /** Texts with these words never show (they still arrive: Android has no way to turn a text away). */
    fun blockingSection(activity: SimpleActivity, redraw: () -> Unit): SettingsSection {
        val mc = activity.messagesConfig
        val s = { id: Int -> activity.getString(id) }
        return SettingsSection(
            s(R.string.ts_blocked_words), listOf<SettingsRow>(
                SettingsRow.Action(s(R.string.ts_block_word), s(R.string.ts_blocked_words_info), icon = org.fossify.commons.R.drawable.plenty_ic_block) { a ->
                    org.plentysoftware.ui.PlentyDialogs.ask(a, s(R.string.ts_block_word), s(R.string.ts_block_word_hint)) { w ->
                        mc.addBlockedKeyword(w)
                        redraw()
                    }
                },
            ) + mc.blockedKeywords.sorted().map { w ->
                SettingsRow.Action(w, value = { s(R.string.ts_unblock) }) {
                    mc.removeBlockedKeyword(w)
                    redraw()
                }
            }
        )
    }

    /** What [askToBeDefault] asks with: the answer comes back to the settings page (see [onDefaultAnswer]). */
    const val REQUEST_DEFAULT_TEXTS = 4702

    /** Asks Android to make this the texting app (if it isn't already). */
    fun askToBeDefault(activity: SimpleActivity) {
        // already the texting app: open Android's default apps, where it can be changed (a tap always does something)
        if (isDefaultTexting(activity)) return openDefaultApps(activity)
        val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val rm = activity.getSystemService(android.app.role.RoleManager::class.java)
            if (rm?.isRoleAvailable(android.app.role.RoleManager.ROLE_SMS) == true) rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_SMS) else null
        } else {
            android.content.Intent(android.provider.Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                .putExtra(android.provider.Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, activity.packageName)
        }
        try {
            if (intent != null) {
                @Suppress("DEPRECATION")
                activity.startActivityForResult(intent, REQUEST_DEFAULT_TEXTS)
            } else {
                activity.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            }
        } catch (_: Exception) {
            org.plentysoftware.ui.DefaultAppGuide.afterAsking(activity, org.plentysoftware.ui.DefaultAppGuide.TEXTS)
        }
    }

    fun openDefaultApps(activity: Activity) {
        try {
            activity.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        } catch (_: Exception) {
        }
    }

    /** Android's answer: if it said no, the steps (restricted settings on Android 13 and later). */
    fun onDefaultAnswer(activity: SimpleActivity, requestCode: Int): Boolean {
        if (requestCode != REQUEST_DEFAULT_TEXTS) return false
        org.plentysoftware.ui.DefaultAppGuide.afterAsking(activity, org.plentysoftware.ui.DefaultAppGuide.TEXTS)
        return true
    }

    fun isDefaultTexting(context: Context) = try {
        android.provider.Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
    } catch (_: Exception) {
        false
    }

    // ------------------------------------------------------------------ Plenty extras (6 Dec 2026)

    const val QUICK_REPLIES_PAGE = "quick_replies"
    const val SOUNDS_PAGE = "sounds"
    const val MUTED_PAGE = "muted"
    private const val PICK_SOUND = 4703
    private var pickingFor: Pair<String, String>? = null

    /** Notifications page: texts on the lock screen, sounds for people and groups, muted conversations. */
    fun notificationSection(activity: SimpleActivity, redraw: () -> Unit): SettingsSection {
        val s = { id: Int -> activity.getString(id) }
        return SettingsSection(
            s(R.string.ts_texts_label), notificationRows(activity) + listOf(
                SettingsRow.Page(s(R.string.ts_sounds), org.fossify.commons.R.drawable.plenty_ic_bell, SOUNDS_PAGE,
                    summary = { MessageExtras.sounds(activity).size.takeIf { it > 0 }?.toString() }),
                SettingsRow.Page(s(R.string.ts_muted), org.fossify.commons.R.drawable.plenty_ic_bell, MUTED_PAGE,
                    summary = { MessageExtras.mutedThreads(activity).size.takeIf { it > 0 }?.toString() }),
            )
        )
    }

    /** Permissions section: whether this is the phone's texting app. */
    fun defaultRow(activity: SimpleActivity): SettingsRow = SettingsRow.Action(
        activity.getString(R.string.ts_default_texts), activity.getString(R.string.ts_default_info),
        value = { activity.getString(if (isDefaultTexting(activity)) R.string.ts_default_yes else R.string.ts_default_no) },
        icon = org.fossify.commons.R.drawable.plenty_ic_message,
    ) { askToBeDefault(activity) }

    private fun quickRepliesPage(activity: SimpleActivity, redraw: () -> Unit): SettingsPage {
        val s = { id: Int -> activity.getString(id) }
        val replies = MessageExtras.quickReplies(activity)
        return SettingsPage(
            QUICK_REPLIES_PAGE, s(R.string.ts_quick_replies), org.fossify.commons.R.drawable.plenty_ic_message, s(R.string.ts_quick_replies_desc), listOf(
                SettingsSection(
                    null, listOf<SettingsRow>(
                        SettingsRow.Action(s(R.string.ts_quick_reply_add), icon = org.fossify.commons.R.drawable.plenty_ic_message) { a ->
                            org.plentysoftware.ui.PlentyDialogs.ask(a, s(R.string.ts_quick_reply_add), s(R.string.ts_quick_reply_hint)) { r ->
                                MessageExtras.setQuickReplies(activity, replies + r)
                                redraw()
                            }
                        },
                    ) + replies.mapIndexed { i, r ->
                        SettingsRow.Action(r, value = { s(R.string.ts_change) }) { a ->
                            org.plentysoftware.ui.PlentyDialogs.choose(a, r, null, listOf(
                                org.plentysoftware.ui.PlentyChoice(s(R.string.ts_quick_reply_edit)) {
                                    org.plentysoftware.ui.PlentyDialogs.ask(a, s(R.string.ts_quick_reply_edit), s(R.string.ts_quick_reply_hint), initial = r) { n ->
                                        MessageExtras.setQuickReplies(activity, replies.toMutableList().also { it[i] = n })
                                        redraw()
                                    }
                                },
                                org.plentysoftware.ui.PlentyChoice(s(R.string.ts_move_up)) {
                                    if (i > 0) MessageExtras.setQuickReplies(activity, replies.toMutableList().also { java.util.Collections.swap(it, i, i - 1) })
                                    redraw()
                                },
                                org.plentysoftware.ui.PlentyChoice(s(org.fossify.commons.R.string.delete), danger = true) {
                                    MessageExtras.setQuickReplies(activity, replies.filterIndexed { j, _ -> j != i })
                                    redraw()
                                },
                            ))
                        }
                    }
                ),
                SettingsSection(null, listOf(SettingsRow.Note(s(R.string.ts_quick_replies_note)))),
            )
        )
    }

    private fun soundsPage(activity: SimpleActivity, redraw: () -> Unit): SettingsPage {
        val s = { id: Int -> activity.getString(id) }
        val all = MessageExtras.sounds(activity)
        fun soundName(uri: String?) = if (uri == null) s(R.string.ts_sound_silent) else try {
            android.media.RingtoneManager.getRingtone(activity, Uri.parse(uri))?.getTitle(activity) ?: uri
        } catch (_: Exception) {
            s(R.string.ts_sound_custom)
        }
        fun row(x: MessageExtras.Sound) = SettingsRow.Action(
            (if (x.key.startsWith("g:")) "👥 " else "") + x.label, value = { soundName(x.uri) },
        ) { a ->
            org.plentysoftware.ui.PlentyDialogs.choose(a, x.label, null, listOf(
                org.plentysoftware.ui.PlentyChoice(s(R.string.ts_sound_change)) { pickSound(activity, x.key, x.label, x.uri) },
                org.plentysoftware.ui.PlentyChoice(s(R.string.ts_sound_remove), danger = true) {
                    MessageExtras.setSound(activity, x.key, x.label, null, remove = true)
                    redraw()
                },
            ))
        }
        return SettingsPage(
            SOUNDS_PAGE, s(R.string.ts_sounds), org.fossify.commons.R.drawable.plenty_ic_bell, s(R.string.ts_sounds_desc), listOf(
                SettingsSection(
                    null, listOf(
                        SettingsRow.Action(s(R.string.ts_sound_add_person), icon = org.fossify.commons.R.drawable.plenty_ic_person) { pickPerson(activity) },
                        SettingsRow.Action(s(R.string.ts_sound_add_group), icon = org.fossify.commons.R.drawable.plenty_ic_person) { pickGroup(activity) },
                    )
                ),
                SettingsSection(s(R.string.ts_sounds_set), all.map { row(it) }.ifEmpty { listOf(SettingsRow.Note(s(R.string.ts_sounds_none))) }),
                SettingsSection(null, listOf(SettingsRow.Note(s(R.string.ts_sounds_note)))),
            )
        )
    }

    private fun pickPerson(activity: SimpleActivity) {
        activity.toast(org.fossify.commons.R.string.loading)
        org.fossify.commons.helpers.ContactsHelper(activity).getContacts(showOnlyContactsWithNumbers = true) { contacts ->
            activity.runOnUiThread {
                if (activity.isDestroyed) return@runOnUiThread
                if (contacts.isEmpty()) return@runOnUiThread activity.toast(org.fossify.commons.R.string.no_contacts_found)
                org.fossify.phone.dialogs.SelectContactDialog(activity, contacts.sorted()) { c ->
                    val number = c.phoneNumbers.firstOrNull()?.normalizedNumber?.ifEmpty { null } ?: c.phoneNumbers.firstOrNull()?.value ?: return@SelectContactDialog
                    pickSound(activity, MessageExtras.personKey(number), c.getNameToDisplay(), null)
                }
            }
        }
    }

    private fun pickGroup(activity: SimpleActivity) {
        org.fossify.commons.helpers.ContactsHelper(activity).getStoredGroups { groups ->
            activity.runOnUiThread {
                if (activity.isDestroyed) return@runOnUiThread
                val names = groups.map { it.title.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
                if (names.isEmpty()) return@runOnUiThread activity.toast(R.string.ts_groups_none)
                androidx.appcompat.app.AlertDialog.Builder(activity).setTitle(R.string.ts_sound_add_group)
                    .setItems(names.toTypedArray()) { _, i -> pickSound(activity, MessageExtras.groupKey(names[i]), names[i], null) }
                    .setNegativeButton(org.fossify.commons.R.string.cancel, null)
                    .showPlenty(activity)
            }
        }
    }

    /** Android's sound picker, for one person or group. */
    private fun pickSound(activity: SimpleActivity, key: String, label: String, current: String?) {
        pickingFor = key to label
        val intent = Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_NOTIFICATION)
            .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TITLE, label)
            .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
            .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, current?.let { Uri.parse(it) })
        try {
            @Suppress("DEPRECATION")
            activity.startActivityForResult(intent, PICK_SOUND)
        } catch (_: Exception) {
            activity.toast(org.fossify.commons.R.string.no_app_found)
        }
    }

    /** The sound picker's answer (from the settings page). */
    fun onResult(activity: SimpleActivity, requestCode: Int, resultCode: Int, data: Intent?, redraw: () -> Unit): Boolean {
        if (requestCode != PICK_SOUND) return false
        val who = pickingFor ?: return true
        pickingFor = null
        if (resultCode != Activity.RESULT_OK) return true
        @Suppress("DEPRECATION")
        val uri = data?.getParcelableExtra<Uri>(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        MessageExtras.setSound(activity, who.first, who.second, uri?.toString())
        redraw()
        return true
    }

    private fun mutedPage(activity: SimpleActivity, redraw: () -> Unit): SettingsPage {
        val s = { id: Int -> activity.getString(id) }
        val muted = MessageExtras.mutedThreads(activity)
        val names = muted.keys.associateWith { id ->
            try {
                activity.conversationsDB.getConversationWithThreadId(id)?.title
            } catch (_: Exception) {
                null
            } ?: id.toString()
        }
        return SettingsPage(
            MUTED_PAGE, s(R.string.ts_muted), org.fossify.commons.R.drawable.plenty_ic_bell, s(R.string.ts_muted_desc), listOf(
                SettingsSection(null, muted.entries.sortedBy { names[it.key] }.map { (id, until) ->
                    SettingsRow.Action(names[id] ?: id.toString(), value = {
                        if (until == MessageExtras.FOREVER) s(R.string.ts_muted_forever) else activity.getString(R.string.ts_muted_until, MessageExtras.whenText(activity, until))
                    }) {
                        MessageExtras.setMuted(activity, id, 0L)
                        activity.toast(org.fossify.messages.R.string.plenty_unmuted)
                        redraw()
                    }
                }.ifEmpty { listOf(SettingsRow.Note(s(R.string.ts_muted_none))) }),
                SettingsSection(null, listOf(SettingsRow.Note(s(R.string.ts_muted_note)))),
            )
        )
    }

    fun notificationRows(activity: SimpleActivity): List<SettingsRow> {
        val mc = activity.messagesConfig
        val s = { id: Int -> activity.getString(id) }
        return listOf(
            SettingsRow.Choice(
                title = s(R.string.ts_lock_screen),
                info = s(R.string.ts_lock_screen_info),
                options = {
                    listOf(
                        LOCK_SCREEN_SENDER_MESSAGE to s(org.fossify.messages.R.string.sender_and_message),
                        LOCK_SCREEN_SENDER to s(org.fossify.messages.R.string.sender_only),
                        LOCK_SCREEN_NOTHING to s(org.fossify.commons.R.string.nothing),
                    )
                },
                get = { mc.lockScreenVisibilitySetting },
                set = { mc.lockScreenVisibilitySetting = it },
            ),
        )
    }

    fun dataSection(activity: SimpleActivity, launchExport: (String) -> Unit, launchImport: () -> Unit) = SettingsSection(
        activity.getString(R.string.ts_messages_data_label), listOf(
            SettingsRow.Action(activity.getString(R.string.ts_export_messages), activity.getString(R.string.ts_export_messages_info)) {
                exportDialog = ExportMessagesDialog(activity) { name -> launchExport("$name.json") }
            },
            SettingsRow.Action(activity.getString(R.string.ts_import_messages)) { launchImport() },
        )
    )

    fun exportTo(activity: SimpleActivity, uri: Uri) {
        activity.toast(org.fossify.commons.R.string.exporting)
        exportDialog?.exportMessages(uri)
    }

    fun importFrom(activity: SimpleActivity, uri: Uri) = MessagesImporter(activity).importMessages(uri)

    fun page(activity: SimpleActivity, id: String, redraw: () -> Unit): SettingsPage? {
        when (id) {
            QUICK_REPLIES_PAGE -> return quickRepliesPage(activity, redraw)
            SOUNDS_PAGE -> return soundsPage(activity, redraw)
            MUTED_PAGE -> return mutedPage(activity, redraw)
        }
        if (id != MESSAGES_PAGE) return null
        val mc = activity.messagesConfig
        val s = { res: Int -> activity.getString(res) }
        val limits = listOf(
            FILE_SIZE_NONE to org.fossify.messages.R.string.mms_file_size_limit_none,
            FILE_SIZE_2_MB to org.fossify.messages.R.string.mms_file_size_limit_2mb,
            FILE_SIZE_1_MB to org.fossify.messages.R.string.mms_file_size_limit_1mb,
            FILE_SIZE_600_KB to org.fossify.messages.R.string.mms_file_size_limit_600kb,
            FILE_SIZE_300_KB to org.fossify.messages.R.string.mms_file_size_limit_300kb,
            FILE_SIZE_200_KB to org.fossify.messages.R.string.mms_file_size_limit_200kb,
            FILE_SIZE_100_KB to org.fossify.messages.R.string.mms_file_size_limit_100kb,
        )
        return SettingsPage(
            MESSAGES_PAGE, s(R.string.ts_messages), org.fossify.commons.R.drawable.plenty_ic_message, s(R.string.ts_messages_desc), listOf(
                SettingsSection(
                    s(R.string.ts_default_label), listOf(
                        SettingsRow.Action(s(R.string.ts_default_texts), s(R.string.ts_default_info), value = {
                            s(if (isDefaultTexting(activity)) R.string.ts_default_yes else R.string.ts_default_no)
                        }) { askToBeDefault(activity) },
                    )
                ),
                SettingsSection(
                    s(R.string.ts_sending_label), listOf(
                        SettingsRow.Page(s(R.string.ts_quick_replies), org.fossify.commons.R.drawable.plenty_ic_message, QUICK_REPLIES_PAGE,
                            summary = { MessageExtras.quickReplies(activity).size.toString() }),
                        SettingsRow.Toggle(s(R.string.ts_char_count), null, { mc.showCharacterCounter }, { mc.showCharacterCounter = it }),
                        SettingsRow.Toggle(s(R.string.ts_simple_chars), s(R.string.ts_simple_chars_info), { mc.useSimpleCharacters }, { mc.useSimpleCharacters = it }),
                        SettingsRow.Toggle(s(R.string.ts_enter_sends), null, { mc.sendOnEnter }, { mc.sendOnEnter = it }),
                        SettingsRow.Toggle(s(R.string.ts_delivery_reports), s(R.string.ts_delivery_reports_info), { mc.enableDeliveryReports }, { mc.enableDeliveryReports = it }),
                        SettingsRow.Toggle(s(R.string.ts_long_as_mms), s(R.string.ts_long_as_mms_info), { mc.sendLongMessageMMS }, { mc.sendLongMessageMMS = it }),
                        SettingsRow.Toggle(s(R.string.ts_group_as_mms), s(R.string.ts_group_as_mms_info), { mc.sendGroupMessageMMS }, { mc.sendGroupMessageMMS = it }),
                        SettingsRow.Toggle(
                            title = s(R.string.ts_mms_carrier_max),
                            info = s(R.string.ts_mms_carrier_max_info),
                            get = { MessageExtras.carrierMax(activity) },
                            set = { MessageExtras.setCarrierMax(activity, it) },
                            summary = { MessageExtras.carrierMaxBytes(activity)?.let { b -> android.text.format.Formatter.formatShortFileSize(activity, b) } },
                        ),
                        SettingsRow.Choice(
                            title = s(R.string.ts_mms_limit),
                            info = s(R.string.ts_mms_limit_info),
                            options = { limits.map { it.first to s(it.second) } },
                            get = { mc.mmsFileSizeLimit },
                            set = { mc.mmsFileSizeLimit = it },
                            visible = { !MessageExtras.carrierMax(activity) || MessageExtras.carrierMaxBytes(activity) == null },
                        ),
                        SettingsRow.Note(s(R.string.ts_no_rcs)),
                    )
                ),
                SettingsSection(
                    s(R.string.ts_codes_label), listOf(
                        SettingsRow.Toggle(s(R.string.ts_copy_codes), s(R.string.ts_copy_codes_info), { MessageExtras.copyCodes(activity) }, { MessageExtras.setCopyCodes(activity, it) }),
                        SettingsRow.Toggle(s(R.string.ts_delete_codes), s(R.string.ts_delete_codes_info), { MessageExtras.deleteCodes(activity) }, { MessageExtras.setDeleteCodes(activity, it) }),
                    )
                ),
                SettingsSection(
                    s(R.string.ts_archive_label), listOf(
                        SettingsRow.Toggle(s(R.string.ts_keep_archived), s(R.string.ts_keep_archived_info), { mc.keepConversationsArchived }, { mc.keepConversationsArchived = it }),
                        SettingsRow.Toggle(s(R.string.ts_recycle_bin), s(R.string.ts_recycle_bin_info), { mc.useRecycleBin }, { mc.useRecycleBin = it }),
                        SettingsRow.Action(
                            title = s(R.string.ts_empty_bin),
                            value = { activity.getString(R.string.ts_bin_count, binCount) },
                            danger = true,
                            visible = { mc.useRecycleBin },
                        ) { emptyBin(activity, redraw) },
                    )
                ),
            )
        )
    }

    private fun emptyBin(activity: SimpleActivity, redraw: () -> Unit) {
        if (binCount == 0) {
            activity.toast(org.fossify.commons.R.string.recycle_bin_empty)
            return
        }
        ConfirmationDialog(
            activity = activity,
            message = "",
            messageId = org.fossify.messages.R.string.empty_recycle_bin_messages_confirmation,
            positive = org.fossify.commons.R.string.yes,
            negative = org.fossify.commons.R.string.no
        ) {
            ensureBackgroundThread {
                activity.emptyMessagesRecycleBin()
                binCount = 0
                activity.runOnUiThread { redraw() }
            }
        }
    }
}
