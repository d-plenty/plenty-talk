package org.plentysoftware.talk.texting

import org.plentysoftware.ui.ask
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
        if (isDefaultTexting(activity)) return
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
                        SettingsRow.Toggle(s(R.string.ts_char_count), null, { mc.showCharacterCounter }, { mc.showCharacterCounter = it }),
                        SettingsRow.Toggle(s(R.string.ts_simple_chars), s(R.string.ts_simple_chars_info), { mc.useSimpleCharacters }, { mc.useSimpleCharacters = it }),
                        SettingsRow.Toggle(s(R.string.ts_enter_sends), null, { mc.sendOnEnter }, { mc.sendOnEnter = it }),
                        SettingsRow.Toggle(s(R.string.ts_delivery_reports), s(R.string.ts_delivery_reports_info), { mc.enableDeliveryReports }, { mc.enableDeliveryReports = it }),
                        SettingsRow.Toggle(s(R.string.ts_long_as_mms), s(R.string.ts_long_as_mms_info), { mc.sendLongMessageMMS }, { mc.sendLongMessageMMS = it }),
                        SettingsRow.Toggle(s(R.string.ts_group_as_mms), s(R.string.ts_group_as_mms_info), { mc.sendGroupMessageMMS }, { mc.sendGroupMessageMMS = it }),
                        SettingsRow.Choice(
                            title = s(R.string.ts_mms_limit),
                            info = s(R.string.ts_mms_limit_info),
                            options = { limits.map { it.first to s(it.second) } },
                            get = { mc.mmsFileSizeLimit },
                            set = { mc.mmsFileSizeLimit = it },
                        ),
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
