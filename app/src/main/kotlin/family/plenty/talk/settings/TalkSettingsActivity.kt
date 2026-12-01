package family.plenty.talk.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import family.plenty.connect.Connect
import family.plenty.settings.ConnectPage
import family.plenty.settings.PlentySettingsScreen
import family.plenty.talk.TalkSync
import family.plenty.talk.TalkBackup
import org.fossify.commons.models.contacts.ContactSource
import family.plenty.settings.SettingsPage
import family.plenty.settings.SettingsRow
import family.plenty.settings.SettingsSection
import family.plenty.settings.SharedPages
import family.plenty.talk.TalkTab
import family.plenty.talk.talkConfig
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.fossify.commons.activities.ManageBlockedNumbersActivity
import org.fossify.commons.dialogs.ChangeDateTimeFormatDialog
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.dialogs.SecurityDialog
import org.fossify.commons.extensions.baseConfig
import org.fossify.commons.extensions.getFileOutputStream
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.extensions.toFileDirItem
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.ON_CLICK_CALL_CONTACT
import org.fossify.commons.helpers.ON_CLICK_VIEW_CONTACT
import org.fossify.commons.helpers.PERMISSION_READ_STORAGE
import org.fossify.commons.helpers.PERMISSION_WRITE_STORAGE
import org.fossify.commons.helpers.PROTECTION_FINGERPRINT
import org.fossify.commons.helpers.SHOW_ALL_TABS
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.isNougatPlus
import org.fossify.commons.helpers.isQPlus
import org.fossify.commons.helpers.isRPlus
import org.fossify.commons.helpers.isTiramisuPlus
import org.fossify.contacts.dialogs.ExportContactsDialog
import org.fossify.contacts.dialogs.ManageAutoBackupsDialog
import org.fossify.contacts.dialogs.ManageVisibleFieldsDialog
import org.fossify.contacts.extensions.cancelScheduledAutomaticBackup
import org.fossify.contacts.extensions.scheduleNextAutomaticBackup
import org.fossify.contacts.extensions.showImportContactsDialog
import org.fossify.contacts.extensions.tryImportContactsFromFile
import org.fossify.contacts.helpers.VcfExporter
import org.fossify.messages.activities.ManageBlockedKeywordsActivity
import org.fossify.messages.dialogs.ExportMessagesDialog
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
import org.fossify.phone.BuildConfig
import org.fossify.phone.R
import org.fossify.phone.activities.ManageSpeedDialActivity
import org.fossify.phone.activities.SimpleActivity
import org.fossify.phone.dialogs.ExportCallHistoryDialog
import org.fossify.phone.dialogs.FilterContactSourcesDialog
import org.fossify.phone.extensions.canLaunchAccountsConfiguration
import org.fossify.phone.extensions.launchAccountsConfiguration
import org.fossify.phone.helpers.RecentsHelper
import org.fossify.phone.models.RecentCall
import java.io.OutputStream
import org.fossify.contacts.extensions.config as contactsConfig
import org.fossify.messages.extensions.config as messagesConfig
import org.fossify.phone.extensions.config as phoneConfig

/**
 * Plenty Talk's settings, Restock style. Phone's, Messages' and Contacts' own settings are all here, under
 * plain names, grouped by what they're about, each with an explanation behind its ⓘ.
 */
class TalkSettingsActivity : SimpleActivity() {
    private lateinit var screen: PlentySettingsScreen
    private var binCount = 0
    private var sources: List<ContactSource>? = null
    private var exportMessagesDialog: ExportMessagesDialog? = null
    private var ignoredExportContactSources = HashSet<String>()

    private val importCalls = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            toast(org.fossify.commons.R.string.importing)
            importCallHistory(uri)
        }
    }

    private val exportCalls = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            toast(org.fossify.commons.R.string.exporting)
            RecentsHelper(this).getRecentCalls(queryLimit = Int.MAX_VALUE) { recents -> exportCallHistory(recents, uri) }
        }
    }

    private val importMessages = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            MessagesImporter(this).importMessages(uri)
        }
    }

    private val exportMessages = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            toast(org.fossify.commons.R.string.exporting)
            exportMessagesDialog?.exportMessages(uri)
        }
    }

    private val pickBackupFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            TalkBackup.setFolder(this, uri)
            screen.draw()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screen = PlentySettingsScreen(this, ::page) { row ->
            if (SharedPages.changesLook(row, this)) {
                recreate()
            }
        }
        screen.onCreate()
    }

    override fun onResume() {
        super.onResume()
        ensureBackgroundThread {
            binCount = try {
                messagesDB.getArchivedCount()
            } catch (_: Exception) {
                0
            }
        }
        screen.onResume()
        ContactsHelper(this).getContactSources {
            sources = it.filter { source -> source.type != org.fossify.commons.helpers.SMT_PRIVATE }
            runOnUiThread { if (!isDestroyed) screen.draw() }
        }
    }

    private fun page(id: String): SettingsPage? = when (id) {
        PlentySettingsScreen.MAIN -> main()
        HOME -> home()
        CALLS -> calls()
        MESSAGES -> messages()
        CONTACTS -> contacts()
        LANGUAGE -> language()
        BLOCKING -> blocking()
        PRIVACY -> privacy()
        DATA -> data()
        ABOUT -> about()
        ACCOUNTS -> accounts()
        BACKUPS -> backups()
        ConnectPage.ID -> ConnectPage.page(
            activity = this,
            kinds = listOf(
                TalkSync.CONTACTS to s(R.string.ts_sync_contacts),
                TalkSync.CALLS to s(R.string.ts_sync_calls),
                TalkSync.MESSAGES to s(R.string.ts_sync_texts),
            ),
            syncNow = {
                toast(org.fossify.commons.R.string.plenty_connect_syncing)
                TalkSync.maybeSync(this, force = true) { problem ->
                    runOnUiThread {
                        toast(problem ?: s(org.fossify.commons.R.string.plenty_connect_sync_done))
                        if (!isDestroyed) screen.draw()
                    }
                }
            },
            redraw = { screen.draw() },
        )
        SharedPages.MAKE_IT_YOURS -> SharedPages.makeItYours(this)
        SharedPages.ACCESSIBILITY -> SharedPages.accessibility(this)
        else -> null
    }

    private fun s(id: Int) = getString(id)

    // ------------------------------------------------------------------ main

    private fun main() = SettingsPage(
        PlentySettingsScreen.MAIN, s(R.string.talk_settings), org.fossify.commons.R.drawable.plenty_ic_call, s(R.string.talk_settings_desc), listOf(
            SettingsSection(
                null, listOf(
                    SettingsRow.Page(s(R.string.ts_home_tabs), org.fossify.commons.R.drawable.plenty_ic_home, HOME),
                    SettingsRow.Page(s(R.string.ts_calls), org.fossify.commons.R.drawable.plenty_ic_call, CALLS),
                    SettingsRow.Page(s(R.string.ts_messages), org.fossify.commons.R.drawable.plenty_ic_message, MESSAGES),
                    SettingsRow.Page(s(R.string.ts_contacts), org.fossify.commons.R.drawable.plenty_ic_person, CONTACTS),
                )
            ),
            SettingsSection(
                null, listOf(
                    SettingsRow.Page(s(org.fossify.commons.R.string.plenty_make_it_yours), org.fossify.commons.R.drawable.plenty_ic_palette, SharedPages.MAKE_IT_YOURS),
                    SettingsRow.Page(s(org.fossify.commons.R.string.plenty_accessibility), org.fossify.commons.R.drawable.plenty_ic_accessibility, SharedPages.ACCESSIBILITY),
                    SettingsRow.Page(s(R.string.ts_language), org.fossify.commons.R.drawable.plenty_ic_globe, LANGUAGE),
                )
            ),
            SettingsSection(
                null, listOf(
                    SettingsRow.Action(s(R.string.ts_notifications), value = { s(R.string.ts_notifications_value) }) { launchCustomizeNotificationsIntent() },
                    SettingsRow.Page(s(R.string.ts_blocking), org.fossify.commons.R.drawable.plenty_ic_block, BLOCKING, visible = { isNougatPlus() }),
                    SettingsRow.Page(s(R.string.ts_privacy), org.fossify.commons.R.drawable.plenty_ic_lock, PRIVACY),
                    SettingsRow.Action(s(R.string.ts_permissions), value = { s(R.string.ts_permissions_value) }) { openAppInfo(it) },
                )
            ),
            SettingsSection(
                null, listOf(
                    SettingsRow.Page(s(R.string.ts_accounts), org.fossify.commons.R.drawable.plenty_ic_sync, ACCOUNTS),
                    SettingsRow.Page(s(R.string.tb_backups), org.fossify.commons.R.drawable.plenty_ic_backup, BACKUPS),
                    SettingsRow.Page(s(R.string.ts_data), org.fossify.commons.R.drawable.plenty_ic_data, DATA),
                )
            ),
            SettingsSection(
                null, listOf(
                    SettingsRow.Action(s(R.string.ts_help), value = { s(R.string.ts_help_value) }) { openLink(it, "$REPO#readme") },
                    SettingsRow.Action(s(R.string.ts_feedback), value = { s(R.string.ts_feedback_value) }) { openLink(it, "$REPO/issues") },
                    SettingsRow.Page(s(R.string.ts_about), org.fossify.commons.R.drawable.plenty_ic_about, ABOUT),
                )
            ),
        )
    )

    // ------------------------------------------------------------------ Home and tabs

    private fun home(): SettingsPage {
        val tc = talkConfig
        fun tabToggle(title: Int, tab: TalkTab) = SettingsRow.Toggle(
            title = s(title),
            get = { tab !in tc.hiddenTabs },
            set = { on -> tc.hiddenTabs = if (on) tc.hiddenTabs - tab else tc.hiddenTabs + tab },
        )
        return SettingsPage(
            HOME, s(R.string.ts_home_tabs), org.fossify.commons.R.drawable.plenty_ic_home, s(R.string.ts_home_tabs_desc), listOf(
                SettingsSection(
                    s(R.string.ts_tabs_label), listOf(
                        tabToggle(R.string.ts_show_calls_tab, TalkTab.CALLS),
                        tabToggle(R.string.ts_show_messages_tab, TalkTab.MESSAGES),
                        tabToggle(R.string.ts_show_contacts_tab, TalkTab.CONTACTS),
                        SettingsRow.Note(s(R.string.ts_tabs_info)),
                        SettingsRow.Choice(
                            title = s(R.string.ts_open_on),
                            options = {
                                tc.shownTabs.map<TalkTab, Pair<TalkTab?, String>> { it to s(it.label) } + (null to s(R.string.ts_last_used))
                            },
                            get = { tc.startTab?.takeIf { it in tc.shownTabs } ?: if (tc.startTab == null) null else TalkTab.HOME },
                            set = { tc.startTab = it },
                        ),
                        SettingsRow.Choice(
                            title = s(R.string.ts_tap_contact),
                            info = s(R.string.ts_tap_contact_info),
                            options = { listOf(ON_CLICK_CALL_CONTACT to s(R.string.ts_tap_call), ON_CLICK_VIEW_CONTACT to s(R.string.ts_tap_view)) },
                            get = { if (baseConfig.onContactClick == ON_CLICK_CALL_CONTACT) ON_CLICK_CALL_CONTACT else ON_CLICK_VIEW_CONTACT },
                            set = { baseConfig.onContactClick = it },
                        ),
                    )
                ),
                SettingsSection(
                    s(R.string.ts_home_label), listOf(
                        SettingsRow.Toggle(
                            title = s(R.string.ts_show_needs_you),
                            info = s(R.string.ts_show_needs_you_info),
                            get = { tc.showNeedsYou },
                            set = { tc.showNeedsYou = it },
                        ),
                        SettingsRow.Choice(
                            title = s(R.string.ts_recent_count),
                            options = { listOf(5, 8, 12, 20).map { it to it.toString() } },
                            get = { tc.recentCount },
                            set = { tc.recentCount = it },
                        ),
                        SettingsRow.Note(s(R.string.ts_pinned_info)),
                    )
                ),
            )
        )
    }

    // ------------------------------------------------------------------ Calls and dialpad

    private fun calls(): SettingsPage {
        val pc = phoneConfig
        return SettingsPage(
            CALLS, s(R.string.ts_calls), org.fossify.commons.R.drawable.plenty_ic_call, s(R.string.ts_calls_desc), listOf(
                SettingsSection(
                    s(R.string.ts_calls_label), listOf(
                        SettingsRow.Toggle(s(R.string.ts_group_calls), s(R.string.ts_group_calls_info), { pc.groupSubsequentCalls }, { pc.groupSubsequentCalls = it }),
                        SettingsRow.Toggle(s(R.string.ts_ask_before_calling), s(R.string.ts_ask_before_calling_info), { pc.showCallConfirmation }, { pc.showCallConfirmation = it }),
                        SettingsRow.Toggle(s(R.string.ts_screen_off_near_ear), s(R.string.ts_screen_off_near_ear_info), { !pc.disableProximitySensor }, { pc.disableProximitySensor = !it }),
                        SettingsRow.Toggle(s(R.string.ts_tap_to_answer), s(R.string.ts_tap_to_answer_info), { pc.disableSwipeToAnswer }, { pc.disableSwipeToAnswer = it }),
                        SettingsRow.Toggle(s(R.string.ts_full_screen_calls), s(R.string.ts_full_screen_calls_info), { pc.alwaysShowFullscreen }, { pc.alwaysShowFullscreen = it }),
                        SettingsRow.Action(s(R.string.ts_calling_accounts), visible = { canLaunchAccountsConfiguration() }) { launchAccountsConfiguration() },
                    )
                ),
                SettingsSection(
                    s(R.string.ts_dialpad_label), listOf(
                        SettingsRow.Action(s(R.string.ts_speed_dial), s(R.string.ts_speed_dial_info)) { startActivity(Intent(this, ManageSpeedDialActivity::class.java)) },
                        SettingsRow.Toggle(s(R.string.ts_open_dialpad), null, { pc.openDialPadAtLaunch }, { pc.openDialPadAtLaunch = it }),
                        SettingsRow.Toggle(s(R.string.ts_hide_dialpad_numbers), s(R.string.ts_hide_dialpad_numbers_info), { pc.hideDialpadNumbers }, { pc.hideDialpadNumbers = it }),
                        SettingsRow.Toggle(s(R.string.ts_dialpad_vibrate), null, { pc.dialpadVibration }, { pc.dialpadVibration = it }),
                        SettingsRow.Toggle(s(R.string.ts_dialpad_tones), null, { pc.dialpadBeeps }, { pc.dialpadBeeps = it }),
                    )
                ),
            )
        )
    }

    // ------------------------------------------------------------------ Messages

    private fun messages(): SettingsPage {
        val mc = messagesConfig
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
            MESSAGES, s(R.string.ts_messages), org.fossify.commons.R.drawable.plenty_ic_message, s(R.string.ts_messages_desc), listOf(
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
                            value = { getString(R.string.ts_bin_count, binCount) },
                            danger = true,
                            visible = { mc.useRecycleBin },
                        ) { emptyBin() },
                    )
                ),
            )
        )
    }

    private fun emptyBin() {
        if (binCount == 0) {
            toast(org.fossify.commons.R.string.recycle_bin_empty)
            return
        }
        ConfirmationDialog(
            activity = this,
            message = "",
            messageId = org.fossify.messages.R.string.empty_recycle_bin_messages_confirmation,
            positive = org.fossify.commons.R.string.yes,
            negative = org.fossify.commons.R.string.no
        ) {
            ensureBackgroundThread {
                emptyMessagesRecycleBin()
                binCount = 0
                runOnUiThread { screen.draw() }
            }
        }
    }

    // ------------------------------------------------------------------ Contacts

    private fun contacts(): SettingsPage {
        val cc = contactsConfig
        return SettingsPage(
            CONTACTS, s(R.string.ts_contacts), org.fossify.commons.R.drawable.plenty_ic_person, s(R.string.ts_contacts_desc), listOf(
                SettingsSection(
                    null, listOf(
                        SettingsRow.Action(s(R.string.ts_which_contacts), s(R.string.ts_which_contacts_info)) { FilterContactSourcesDialog(this) {} },
                        SettingsRow.Action(s(R.string.ts_contact_fields)) { ManageVisibleFieldsDialog(this) {} },
                        SettingsRow.Toggle(s(R.string.ts_merge_duplicates), s(R.string.ts_merge_duplicates_info), { cc.mergeDuplicateContacts }, { cc.mergeDuplicateContacts = it }),
                        SettingsRow.Toggle(s(R.string.ts_private_contacts), s(R.string.ts_private_contacts_info), { cc.showPrivateContacts }, { cc.showPrivateContacts = it }),
                    )
                ),
                SettingsSection(
                    s(R.string.ts_list_label), listOf(
                        SettingsRow.Toggle(s(R.string.ts_only_with_numbers), null, { cc.showOnlyContactsWithNumbers }, { cc.showOnlyContactsWithNumbers = it }),
                        SettingsRow.Toggle(s(R.string.ts_contact_photos), null, { cc.showContactThumbnails }, { cc.showContactThumbnails = it }),
                        SettingsRow.Toggle(s(R.string.ts_numbers_in_list), null, { cc.showPhoneNumbers }, { cc.showPhoneNumbers = it }),
                    )
                ),
            )
        )
    }

    // ------------------------------------------------------------------ Language and region

    private fun language() = SettingsPage(
        LANGUAGE, s(R.string.ts_language), org.fossify.commons.R.drawable.plenty_ic_globe, s(R.string.ts_language_desc), listOf(
            SettingsSection(
                null, listOf(
                    SettingsRow.Action(
                        title = s(R.string.ts_app_language),
                        value = { java.util.Locale.getDefault().displayLanguage },
                        visible = { isTiramisuPlus() },
                    ) { launchChangeAppLanguageIntent() },
                    SettingsRow.Action(s(R.string.ts_date_time)) { ChangeDateTimeFormatDialog(this) { screen.draw() } },
                    SettingsRow.Toggle(s(R.string.ts_surname_first), s(R.string.ts_surname_first_info), { baseConfig.startNameWithSurname }, { baseConfig.startNameWithSurname = it }),
                    SettingsRow.Toggle(s(R.string.ts_format_numbers), s(R.string.ts_format_numbers_info), { baseConfig.formatPhoneNumbers }, { baseConfig.formatPhoneNumbers = it }),
                )
            ),
        )
    )

    // ------------------------------------------------------------------ Blocking

    private fun blocking() = SettingsPage(
        BLOCKING, s(R.string.ts_blocking), org.fossify.commons.R.drawable.plenty_ic_block, s(R.string.ts_blocking_desc), listOf(
            SettingsSection(
                null, listOf(
                    SettingsRow.Action(s(R.string.ts_blocked_numbers), s(R.string.ts_blocked_numbers_info)) {
                        startActivity(Intent(this, ManageBlockedNumbersActivity::class.java))
                    },
                    SettingsRow.Action(s(R.string.ts_blocked_words), s(R.string.ts_blocked_words_info)) {
                        startActivity(Intent(this, ManageBlockedKeywordsActivity::class.java))
                    },
                )
            ),
        )
    )

    // ------------------------------------------------------------------ Privacy and security

    private fun privacy(): SettingsPage {
        val mc = messagesConfig
        return SettingsPage(
            PRIVACY, s(R.string.ts_privacy), org.fossify.commons.R.drawable.plenty_ic_lock, s(R.string.ts_privacy_desc), listOf(
                SettingsSection(
                    null, listOf(
                        SettingsRow.Toggle(s(R.string.ts_lock_app), s(R.string.ts_lock_app_info), { baseConfig.isAppPasswordProtectionOn }, { toggleAppLock() }),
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
                ),
            )
        )
    }

    /** Fossify Messages' app lock, unchanged: set a fingerprint, PIN or pattern, or take it off. */
    private fun toggleAppLock() {
        val config = baseConfig
        val tabToShow = if (config.isAppPasswordProtectionOn) config.appProtectionType else SHOW_ALL_TABS
        SecurityDialog(activity = this, requiredHash = config.appPasswordHash, showTabIndex = tabToShow) { hash, type, success ->
            if (success) {
                val wasOn = config.isAppPasswordProtectionOn
                config.isAppPasswordProtectionOn = !wasOn
                config.appPasswordHash = if (wasOn) "" else hash
                config.appProtectionType = type
                if (config.isAppPasswordProtectionOn) {
                    val done = if (type == PROTECTION_FINGERPRINT) {
                        org.fossify.commons.R.string.fingerprint_setup_successfully
                    } else {
                        org.fossify.commons.R.string.protection_setup_successfully
                    }
                    ConfirmationDialog(this, "", done, org.fossify.commons.R.string.ok, 0) { }
                }
            }
            screen.draw()
        }
    }

    // ------------------------------------------------------------------ Accounts and sync

    private fun accounts(): SettingsPage {
        val client = Connect.client(this)
        val all = sources
        val dav = all?.filter { it.type.startsWith(DAVX_TYPE) }.orEmpty()
        val others = all?.filter { !it.type.startsWith(DAVX_TYPE) }.orEmpty()
        fun sourceToggle(source: ContactSource) = SettingsRow.Toggle(
            title = source.publicName.ifEmpty { source.name },
            summary = { getString(R.string.ts_account_contacts, source.count) },
            get = { source.getFullIdentifier() !in baseConfig.ignoredContactSources },
            set = { on ->
                val ignored = HashSet(baseConfig.ignoredContactSources)
                if (on) ignored.remove(source.getFullIdentifier()) else ignored.add(source.getFullIdentifier())
                baseConfig.ignoredContactSources = ignored
            },
        )

        val davRows = ArrayList<SettingsRow>(dav.map { sourceToggle(it) })
        davRows.add(
            if (isPackageInstalledSafe(DAVX_PACKAGE)) {
                SettingsRow.Action(s(R.string.ts_open_davx)) { openApp(DAVX_PACKAGE) }
            } else {
                SettingsRow.Action(s(R.string.ts_get_davx), s(R.string.ts_get_davx_info)) { openLink(it, "https://f-droid.org/packages/$DAVX_PACKAGE/") }
            }
        )

        val otherRows = ArrayList<SettingsRow>(others.map { sourceToggle(it) })
        otherRows.add(SettingsRow.Action(s(R.string.ts_add_account), s(R.string.ts_add_account_info)) {
            try {
                startActivity(Intent(Settings.ACTION_ADD_ACCOUNT))
            } catch (_: Exception) {
            }
        })
        otherRows.add(SettingsRow.Action(s(R.string.ts_phone_sync_settings)) {
            try {
                startActivity(Intent(Settings.ACTION_SYNC_SETTINGS))
            } catch (_: Exception) {
            }
        })

        return SettingsPage(
            ACCOUNTS, s(R.string.ts_accounts), org.fossify.commons.R.drawable.plenty_ic_sync, s(R.string.ts_accounts_desc), listOf(
                SettingsSection(
                    s(org.fossify.commons.R.string.plenty_connect_recommended), listOf(
                        SettingsRow.Page(
                            title = s(org.fossify.commons.R.string.plenty_connect),
                            icon = org.fossify.commons.R.drawable.plenty_ic_sync,
                            pageId = ConnectPage.ID,
                            summary = {
                                if (client.isJoined) getString(org.fossify.commons.R.string.plenty_connect_connected, client.serverName ?: "")
                                else s(org.fossify.commons.R.string.plenty_connect_not_set_up)
                            },
                        ),
                    )
                ),
                SettingsSection("DAVx⁵", davRows),
                SettingsSection(s(R.string.ts_other_accounts), otherRows),
                SettingsSection(null, listOf(SettingsRow.Note(s(R.string.ts_accounts_note)))),
            )
        )
    }

    private fun isPackageInstalledSafe(name: String) = try {
        packageManager.getPackageInfo(name, 0)
        true
    } catch (_: Exception) {
        false
    }

    private fun openApp(name: String) {
        packageManager.getLaunchIntentForPackage(name)?.let { startActivity(it) }
    }

    // ------------------------------------------------------------------ Backups

    private fun backups() = SettingsPage(
        BACKUPS, s(R.string.tb_backups), org.fossify.commons.R.drawable.plenty_ic_backup, s(R.string.tb_backups_desc), listOf(
            SettingsSection(
                null, listOf(
                    SettingsRow.Action(s(R.string.tb_back_up_now), value = {
                        TalkBackup.lastProblem(this) ?: TalkBackup.last(this).let {
                            if (it == 0L) s(R.string.tb_never)
                            else getString(R.string.tb_last, android.text.format.DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS))
                        }
                    }) {
                        toast(R.string.tb_backing_up)
                        TalkBackup.backUp(this) { problem ->
                            runOnUiThread {
                                toast(problem ?: s(R.string.tb_done))
                                if (!isDestroyed) screen.draw()
                            }
                        }
                    },
                    SettingsRow.Toggle(s(R.string.tb_daily), s(R.string.tb_daily_info), { TalkBackup.daily(this) }, { TalkBackup.setDaily(this, it) }),
                )
            ),
            SettingsSection(
                s(R.string.tb_where_label), listOf(
                    SettingsRow.Action(s(R.string.tb_folder), s(R.string.tb_folder_info), value = { TalkBackup.folderName(this) ?: s(R.string.tb_pick_folder) }) {
                        try {
                            pickBackupFolder.launch(null)
                        } catch (_: ActivityNotFoundException) {
                            toast(org.fossify.commons.R.string.system_service_disabled)
                        }
                    },
                    SettingsRow.Toggle(
                        title = s(R.string.tb_to_server),
                        info = s(R.string.tb_to_server_info),
                        get = { TalkBackup.toServer(this) },
                        set = { TalkBackup.setToServer(this, it) },
                        visible = { Connect.client(this).isJoined },
                    ),
                )
            ),
            SettingsSection(null, listOf(SettingsRow.Note(s(R.string.tb_restore_note)))),
        )
    )

    // ------------------------------------------------------------------ Your data

    private fun data(): SettingsPage {
        val cc = contactsConfig
        return SettingsPage(
            DATA, s(R.string.ts_data), org.fossify.commons.R.drawable.plenty_ic_data, s(R.string.ts_data_desc), listOf(
                SettingsSection(
                    s(R.string.ts_calls_data_label), listOf(
                        SettingsRow.Action(s(R.string.ts_export_calls)) {
                            ExportCallHistoryDialog(this) { name -> exportCalls.launch("$name.json") }
                        },
                        SettingsRow.Action(s(R.string.ts_import_calls)) {
                            importCalls.launch(arrayOf("application/json", "application/octet-stream"))
                        },
                    )
                ),
                SettingsSection(
                    s(R.string.ts_messages_data_label), listOf(
                        SettingsRow.Action(s(R.string.ts_export_messages), s(R.string.ts_export_messages_info)) {
                            exportMessagesDialog = ExportMessagesDialog(this) { name -> exportMessages.launch("$name.json") }
                        },
                        SettingsRow.Action(s(R.string.ts_import_messages)) {
                            importMessages.launch(arrayOf("application/json", "application/xml", "text/xml", "application/octet-stream"))
                        },
                    )
                ),
                SettingsSection(
                    s(R.string.ts_contacts_data_label), listOf(
                        SettingsRow.Action(s(R.string.ts_export_contacts)) { tryExportContacts() },
                        SettingsRow.Action(s(R.string.ts_import_contacts)) { tryImportContacts() },
                        SettingsRow.Toggle(
                            title = s(R.string.ts_auto_backup),
                            info = s(R.string.ts_auto_backup_info),
                            get = { cc.autoBackup },
                            set = { on ->
                                if (on) {
                                    ManageAutoBackupsDialog(activity = this, onSuccess = {
                                        cc.autoBackup = true
                                        scheduleNextAutomaticBackup()
                                        screen.draw()
                                    })
                                } else {
                                    cancelScheduledAutomaticBackup()
                                    cc.autoBackup = false
                                }
                            },
                            visible = { isRPlus() },
                        ),
                        SettingsRow.Action(s(R.string.ts_auto_backup_manage), visible = { isRPlus() && cc.autoBackup }) {
                            ManageAutoBackupsDialog(activity = this, onSuccess = { scheduleNextAutomaticBackup() })
                        },
                    )
                ),
            )
        )
    }

    private fun importCallHistory(uri: Uri) {
        try {
            val json = contentResolver.openInputStream(uri)!!.use { it.bufferedReader().readText() }
            val calls = Json.decodeFromString<List<RecentCall>>(json)
            if (calls.isEmpty()) {
                toast(org.fossify.commons.R.string.no_entries_for_importing)
                return
            }
            RecentsHelper(this).restoreRecentCalls(this, calls) {
                toast(org.fossify.commons.R.string.importing_successful)
            }
        } catch (_: SerializationException) {
            toast(org.fossify.commons.R.string.invalid_file_format)
        } catch (_: IllegalArgumentException) {
            toast(org.fossify.commons.R.string.invalid_file_format)
        } catch (e: Exception) {
            showErrorToast(e)
        }
    }

    private fun exportCallHistory(recents: List<RecentCall>, uri: Uri) {
        if (recents.isEmpty()) {
            toast(org.fossify.commons.R.string.no_entries_for_exporting)
            return
        }
        try {
            contentResolver.openOutputStream(uri)!!.use { it.write(Json.encodeToString(recents).toByteArray()) }
            toast(org.fossify.commons.R.string.exporting_successful)
        } catch (e: Exception) {
            showErrorToast(e)
        }
    }

    // Fossify Contacts' import and export, unchanged
    private fun tryImportContacts() {
        if (isQPlus()) {
            Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/x-vcard"
                try {
                    startActivityForResult(this, PICK_IMPORT_SOURCE_INTENT)
                } catch (_: ActivityNotFoundException) {
                    toast(org.fossify.commons.R.string.system_service_disabled)
                } catch (e: Exception) {
                    showErrorToast(e)
                }
            }
        } else {
            handlePermission(PERMISSION_READ_STORAGE) {
                if (it) {
                    org.fossify.commons.dialogs.FilePickerDialog(this) { path -> showImportContactsDialog(path) {} }
                }
            }
        }
    }

    private fun tryExportContacts() {
        val cc = contactsConfig
        if (isQPlus()) {
            ExportContactsDialog(this, cc.lastExportPath, true) { file, ignoredSources ->
                ignoredExportContactSources = ignoredSources
                Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    type = "text/x-vcard"
                    putExtra(Intent.EXTRA_TITLE, file.name)
                    addCategory(Intent.CATEGORY_OPENABLE)
                    try {
                        startActivityForResult(this, PICK_EXPORT_FILE_INTENT)
                    } catch (_: ActivityNotFoundException) {
                        toast(org.fossify.commons.R.string.no_app_found)
                    } catch (e: Exception) {
                        showErrorToast(e)
                    }
                }
            }
        } else {
            handlePermission(PERMISSION_WRITE_STORAGE) {
                if (it) {
                    ExportContactsDialog(this, cc.lastExportPath, false) { file, ignoredSources ->
                        getFileOutputStream(file.toFileDirItem(this), true) { stream -> exportContactsTo(ignoredSources, stream) }
                    }
                }
            }
        }
    }

    private fun exportContactsTo(ignoredSources: HashSet<String>, outputStream: OutputStream?) {
        ContactsHelper(this).getContacts(true, false, ignoredSources) { contacts ->
            if (contacts.isEmpty()) {
                toast(org.fossify.commons.R.string.no_entries_for_exporting)
            } else {
                VcfExporter().exportContacts(context = this, outputStream = outputStream, contacts = contacts, showExportingToast = true) { result ->
                    toast(
                        when (result) {
                            VcfExporter.ExportResult.EXPORT_OK -> org.fossify.commons.R.string.exporting_successful
                            VcfExporter.ExportResult.EXPORT_PARTIAL -> org.fossify.commons.R.string.exporting_some_entries_failed
                            else -> org.fossify.commons.R.string.exporting_failed
                        }
                    )
                }
            }
        }
    }

    @Deprecated("Fossify Contacts' import and export use activity results")
    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        super.onActivityResult(requestCode, resultCode, resultData)
        val uri = resultData?.data
        if (resultCode != Activity.RESULT_OK || uri == null) {
            return
        }
        if (requestCode == PICK_IMPORT_SOURCE_INTENT) {
            tryImportContactsFromFile(uri) {}
        } else if (requestCode == PICK_EXPORT_FILE_INTENT) {
            try {
                exportContactsTo(ignoredExportContactSources, contentResolver.openOutputStream(uri))
            } catch (e: Exception) {
                showErrorToast(e)
            }
        }
    }

    // ------------------------------------------------------------------ About

    private fun about() = SettingsPage(
        ABOUT, s(R.string.ts_about), org.fossify.commons.R.drawable.plenty_ic_about, s(R.string.ts_about_desc), listOf(
            SettingsSection(
                null, listOf(
                    SettingsRow.Action(s(R.string.ts_version), value = { BuildConfig.VERSION_NAME }) { },
                    SettingsRow.Action(s(R.string.ts_licence), value = { s(R.string.ts_licence_value) }) { openLink(it, "$REPO/blob/main/LICENSE") },
                    SettingsRow.Action(s(R.string.ts_source), value = { REPO.removePrefix("https://") }) { openLink(it, REPO) },
                    SettingsRow.Action(s(R.string.ts_built_on), value = { s(R.string.ts_built_on_value) }) { openLink(it, "https://fossify.org") },
                )
            ),
            SettingsSection(null, listOf(SettingsRow.Note(s(R.string.ts_privacy_note)))),
        )
    )

    // ------------------------------------------------------------------ helpers

    private fun openLink(activity: Activity, url: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            activity.toast(org.fossify.commons.R.string.no_app_found)
        }
    }

    private fun openAppInfo(activity: Activity) {
        try {
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        } catch (_: Exception) {
        }
    }

    companion object {
        const val HOME = "home"
        const val CALLS = "calls"
        const val MESSAGES = "messages"
        const val CONTACTS = "contacts"
        const val LANGUAGE = "language"
        const val BLOCKING = "blocking"
        const val PRIVACY = "privacy"
        const val DATA = "data"
        const val ABOUT = "about"
        const val ACCOUNTS = "accounts"
        const val BACKUPS = "backups"
        private const val DAVX_TYPE = "bitfire.at.davdroid"
        private const val DAVX_PACKAGE = "at.bitfire.davdroid"
        private const val REPO = "https://github.com/d-plenty/plenty-talk"
        private const val PICK_IMPORT_SOURCE_INTENT = 1
        private const val PICK_EXPORT_FILE_INTENT = 2
    }
}
