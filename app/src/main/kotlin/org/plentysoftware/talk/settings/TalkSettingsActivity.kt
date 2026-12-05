package org.plentysoftware.talk.settings

import org.plentysoftware.ui.ask
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import org.plentysoftware.connect.Connect
import org.plentysoftware.settings.ConnectPage
import org.plentysoftware.settings.PlentySettingsScreen
import org.plentysoftware.talk.TalkSync
import org.plentysoftware.talk.TalkBackup
import org.plentysoftware.talk.texting.Texting
import org.fossify.commons.models.contacts.ContactSource
import org.plentysoftware.settings.SettingsPage
import org.plentysoftware.settings.SettingsRow
import org.plentysoftware.settings.SettingsSection
import org.plentysoftware.settings.SharedPages
import org.plentysoftware.talk.Flavour
import org.plentysoftware.talk.TalkTab
import org.plentysoftware.talk.talkConfig
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.fossify.commons.extensions.addBlockedNumber
import org.fossify.commons.extensions.deleteBlockedNumber
import org.fossify.commons.extensions.getBlockedNumbers
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.dialogs.SecurityDialog
import org.fossify.commons.extensions.baseConfig
import org.fossify.commons.extensions.isDefaultDialer
import org.fossify.commons.extensions.getFileOutputStream
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.extensions.toFileDirItem
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.getMyContactsCursor
import org.fossify.commons.extensions.getPhoneNumberTypeText
import org.plentysoftware.ui.PlentyDialogs
import org.plentysoftware.ui.showPlenty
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
import org.fossify.contacts.dialogs.ExportContactsDialog
import org.fossify.contacts.dialogs.ManageAutoBackupsDialog
import org.fossify.contacts.dialogs.ManageVisibleFieldsDialog
import org.fossify.contacts.extensions.cancelScheduledAutomaticBackup
import org.fossify.contacts.extensions.scheduleNextAutomaticBackup
import org.fossify.contacts.extensions.showImportContactsDialog
import org.fossify.contacts.extensions.tryImportContactsFromFile
import org.fossify.contacts.helpers.VcfExporter
import org.fossify.phone.BuildConfig
import org.fossify.phone.R
import org.fossify.phone.activities.SimpleActivity
import org.fossify.phone.dialogs.ExportCallHistoryDialog
import org.fossify.phone.dialogs.FilterContactSourcesDialog
import org.fossify.phone.extensions.canLaunchAccountsConfiguration
import org.fossify.phone.extensions.launchAccountsConfiguration
import org.fossify.phone.helpers.RecentsHelper
import org.fossify.phone.models.RecentCall
import java.io.OutputStream
import org.fossify.contacts.extensions.config as contactsConfig
import org.fossify.phone.extensions.config as phoneConfig

/**
 * Plenty Talk's settings, Restock style. Phone's, Messages' and Contacts' own settings are all here, under
 * plain names, grouped by what they're about, each with an explanation behind its ⓘ.
 */
class TalkSettingsActivity : SimpleActivity() {
    private lateinit var screen: PlentySettingsScreen
    private var sources: List<ContactSource>? = null
    private var ignoredExportContactSources = HashSet<String>()

    /** The password the next exported file is locked with (asked before picking where it goes), or null. */
    private var exportPassword: CharArray? = null

    /** Asks about a password, then picks where the file goes (named ….locked when it has one). */
    private fun exportWithPassword(name: String, launch: (String) -> Unit) {
        org.plentysoftware.share.PlentyProtect.askPassword(this) { pw ->
            exportPassword = pw
            launch(if (pw != null) name + org.plentysoftware.share.PlentyProtect.SUFFIX else name)
        }
    }

    private val importCalls = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            org.plentysoftware.share.PlentyProtect.prepareImport(this, uri) {
                toast(org.fossify.commons.R.string.importing)
                importCallHistory(uri)
            }
        }
    }

    private val exportCalls = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            org.plentysoftware.share.PlentyProtect.expect(uri, exportPassword)
            exportPassword = null
            toast(org.fossify.commons.R.string.exporting)
            RecentsHelper(this).getRecentCalls(queryLimit = Int.MAX_VALUE) { recents -> exportCallHistory(recents, uri) }
        }
    }

    private val importMessages = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            org.plentysoftware.share.PlentyProtect.prepareImport(this, uri) { Texting.importFrom(this, uri) }
        }
    }

    private val exportMessages = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            org.plentysoftware.share.PlentyProtect.expect(uri, exportPassword)
            exportPassword = null
            Texting.exportTo(this, uri)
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
        // Move your data brought something in: hand each part to its own import
        if (savedInstanceState == null) intent.getStringArrayExtra(EXTRA_IMPORT)?.let { importParts(it) }
    }

    private fun importParts(paths: Array<String>) {
        // only what Move your data unpacked here (this page can be opened by other apps: they can't hand it a file)
        val ours = java.io.File(cacheDir, org.plentysoftware.talk.TalkData.IMPORT_DIR).canonicalPath + java.io.File.separator
        paths.map { java.io.File(it) }.filter { it.exists() && it.canonicalPath.startsWith(ours) }.forEach { file ->
            when (file.name) {
                "contacts.vcf" -> showImportContactsDialog(file.absolutePath) {}
                "calls.json" -> if (Flavour.calls) importCallHistory(Uri.fromFile(file))
                "texts.json" -> if (Texting.available) Texting.importFrom(this, Uri.fromFile(file))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ensureBackgroundThread {
            Texting.refreshCounts(this)
        }
        screen.onResume()
        ContactsHelper(this).getStoredGroups { all ->
            val theirs = org.plentysoftware.connect.FamilyContacts.mirrorGroupIds(this)
            groupNames = all.filter { (it.id ?: -1L) !in theirs }.map { it.title }.distinct()
            if (!isDestroyed) screen.draw()
        }
        ContactsHelper(this).getContactSources {
            sources = it.filter { source -> source.type != org.fossify.commons.helpers.SMT_PRIVATE }
            runOnUiThread { if (!isDestroyed) screen.draw() }
        }
    }

    /** Your contact groups (not ones shared with you), as last read. */
    private var groupNames: List<String> = emptyList()

    /** Where each contact group is kept, and who it's shared with. */
    private fun groups(): SettingsPage {
        fun where(g: String) = when (org.plentysoftware.talk.ContactGroups.placeOf(this, g)) {
            org.plentysoftware.share.ShareSheet.Place.DEVICE -> s(R.string.ts_groups_phone_only)
            org.plentysoftware.share.ShareSheet.Place.FAMILY -> org.plentysoftware.share.Sharing.label(this, org.plentysoftware.talk.ContactGroups.shareOf(this, g))
            org.plentysoftware.share.ShareSheet.Place.ACCOUNT -> s(R.string.ts_groups_on_account)
        }
        val rows: List<SettingsRow> = groupNames.map { g ->
            SettingsRow.Action(g, value = { where(g) }, icon = org.fossify.commons.R.drawable.plenty_ic_person) { a ->
                org.plentysoftware.share.ShareSheet.show(a, g, org.plentysoftware.talk.ContactGroups.shareOf(this, g), org.plentysoftware.talk.ContactGroups.placeOf(this, g)) { share, place ->
                    org.plentysoftware.talk.ContactGroups.set(this, g, share, place)
                    screen.draw()
                    org.plentysoftware.talk.TalkSync.maybeSync(this, force = true)
                }
            }
        }
        return SettingsPage(
            GROUPS, s(R.string.ts_groups), org.fossify.commons.R.drawable.plenty_ic_person, s(R.string.ts_groups_desc), listOf(
                SettingsSection(s(R.string.ts_groups_yours), rows.ifEmpty { listOf(SettingsRow.Note(s(R.string.ts_groups_none))) }),
                SettingsSection(null, listOf(SettingsRow.Note(s(R.string.ts_groups_note)))),
            )
        )
    }

    private fun page(id: String): SettingsPage? = when (id) {
        PlentySettingsScreen.MAIN -> main()
        GROUPS -> groups()
        HOME -> home()
        CALLS -> calls()
        CONTACTS -> contacts()
        BLOCKING -> blocking()
        PRIVACY -> privacy()
        DATA -> data()
        NOTIFICATIONS -> notifications()
        VOICEMAIL -> org.plentysoftware.talk.calls.Voicemail.page(this) { screen.draw() }
        ABOUT -> about()
        ACCOUNTS -> accounts()
        BACKUPS -> backups()
        SPEED_DIAL -> speedDial()
        ConnectPage.ID -> ConnectPage.page(
            activity = this,
            kinds = listOf(
                TalkSync.CONTACTS to s(R.string.ts_sync_contacts),
            ) + (if (Flavour.calls) listOf(TalkSync.CALLS to s(R.string.ts_sync_calls)) else emptyList()) + (if (Texting.available) listOf(TalkSync.MESSAGES to s(R.string.ts_sync_texts)) else emptyList()),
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
        else -> SharedPages.shared(this, id) { screen.draw() } ?: Texting.page(this, id) { screen.draw() }
    }

    private fun s(id: Int) = getString(id)
    private fun s(id: Int, vararg a: Any) = getString(id, *a)

    // ------------------------------------------------------------------ speed dial

    /** Hold 1 to 9 on the dial pad to call someone. */
    private fun speedDial(): SettingsPage {
        val pc = phoneConfig
        val values = pc.getSpeedDialValues().sortedBy { it.id }
        fun save(change: (org.fossify.phone.models.SpeedDial) -> Unit, key: Int) {
            val all = phoneConfig.getSpeedDialValues()
            all.firstOrNull { it.id == key }?.let(change)
            phoneConfig.speedDial = com.google.gson.Gson().toJson(all)
            screen.draw()
        }
        fun set(key: Int, name: String, number: String, type: Int?, label: String?) = save({ it.displayName = name; it.number = number; it.type = type; it.label = label }, key)
        val rows = values.filter { it.id in 1..9 }.map { d ->
            SettingsRow.Action(
                title = s(R.string.ts_speed_dial_key, d.id),
                value = { if (d.isValid()) d.getName(this).ifEmpty { d.number } else s(R.string.ts_speed_dial_none) },
            ) { a ->
                val choices = arrayListOf(s(R.string.ts_speed_dial_pick), s(R.string.ts_speed_dial_type))
                if (d.isValid()) choices.add(s(R.string.ts_speed_dial_clear))
                androidx.appcompat.app.AlertDialog.Builder(a).setTitle(s(R.string.ts_speed_dial_key, d.id))
                    .setItems(choices.toTypedArray()) { _, which ->
                        when (which) {
                            0 -> pickSpeedDialContact { name, number, type, label -> set(d.id, name, number, type, label) }
                            1 -> PlentyDialogs.ask(a, s(R.string.ts_speed_dial_type), s(R.string.ts_block_hint), initial = if (d.displayName.isEmpty()) d.number else "") { n ->
                                set(d.id, "", n, null, null)
                            }
                            else -> set(d.id, "", "", null, null)
                        }
                    }.setNegativeButton(org.fossify.commons.R.string.cancel, null).showPlenty(a)
            }
        }
        return SettingsPage(SPEED_DIAL, s(R.string.ts_speed_dial), org.fossify.commons.R.drawable.plenty_ic_call, s(R.string.ts_speed_dial_info), listOf(SettingsSection(null, rows)))
    }

    /** Picks a contact (and which of their numbers) for speed dial. */
    private fun pickSpeedDialContact(done: (name: String, number: String, type: Int?, label: String?) -> Unit) {
        toast(org.fossify.commons.R.string.loading)
        org.fossify.commons.helpers.ContactsHelper(this).getContacts(showOnlyContactsWithNumbers = true) { contacts ->
            ensureBackgroundThread {
                val all = ArrayList(contacts)
                try {
                    val cursor = getMyContactsCursor(favoritesOnly = false, withPhoneNumbersOnly = true)
                    all.addAll(org.fossify.commons.helpers.MyContactsContentProvider.getContacts(this, cursor))
                } catch (_: Exception) {
                    // private contacts are optional here
                }
                all.sort()
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    if (all.isEmpty()) {
                        toast(org.fossify.commons.R.string.no_contacts_found)
                        return@runOnUiThread
                    }
                    org.fossify.phone.dialogs.SelectContactDialog(this, all) { c ->
                        val numbers = c.phoneNumbers
                        if (numbers.size <= 1) {
                            numbers.firstOrNull()?.let { done(c.getNameToDisplay(), it.value, null, null) }
                        } else {
                            val labels = numbers.map { "${it.value} (${getPhoneNumberTypeText(it.type, it.label)})" }.toTypedArray()
                            androidx.appcompat.app.AlertDialog.Builder(this).setTitle(c.getNameToDisplay())
                                .setItems(labels) { _, i -> numbers[i].let { done(c.getNameToDisplay(), it.value, it.type, it.label) } }
                                .showPlenty(this)
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ main

    private fun main(): SettingsPage {
        SharedPages.issuesUrl = "$REPO/issues"
        return SharedPages.main(
            context = this,
            icon = org.fossify.commons.R.drawable.plenty_ic_call,
            description = s(R.string.talk_settings_desc),
            appSections = listOf(
                SettingsSection(
                    s(R.string.tl_app), listOf(
                        SettingsRow.Page(s(R.string.ts_home_tabs), org.fossify.commons.R.drawable.plenty_ic_home, HOME),
                        SettingsRow.Page(s(R.string.ts_calls), org.fossify.commons.R.drawable.plenty_ic_call, CALLS, visible = { Flavour.calls }),
                    ) + Texting.mainRows(this) + listOf(
                        SettingsRow.Page(s(R.string.ts_contacts), org.fossify.commons.R.drawable.plenty_ic_person, CONTACTS),
                        SettingsRow.Page(s(R.string.ts_blocking), org.fossify.commons.R.drawable.plenty_ic_block, BLOCKING, visible = { isNougatPlus() }),
                    )
                ),
            ),
            // one Notifications row: what texts show on the lock screen, sounds for people and groups, muted
            // conversations, then Android's own notification settings (agreed 6 Dec 2026)
            notificationsPage = NOTIFICATIONS,
            permissionRows = permissionRows(),
            connectRows = listOf(
                SettingsRow.Page(s(R.string.ts_groups), org.fossify.commons.R.drawable.plenty_ic_person, GROUPS,
                    summary = { org.plentysoftware.talk.ContactGroups.shared(this).size.takeIf { it > 0 }?.toString() }),
                SettingsRow.Page(s(R.string.ts_accounts), org.fossify.commons.R.drawable.plenty_ic_person, ACCOUNTS),
            ),
            backupRows = listOf(
                SettingsRow.Page(s(R.string.tb_backups), org.fossify.commons.R.drawable.plenty_ic_backup, BACKUPS),
            ),
            dataPage = DATA,
            helpUrl = "$REPO#readme",
            aboutPage = ABOUT,
        )
    }

    // ------------------------------------------------------------------ Home and tabs

    private fun home(): SettingsPage {
        val tc = talkConfig
        fun tabToggle(title: Int, tab: TalkTab) = SettingsRow.Toggle(
            title = s(title),
            get = { tab !in tc.hiddenTabs },
            set = { on ->
                val hidden = if (on) tc.hiddenTabs - tab else tc.hiddenTabs + tab
                // one tab always stays
                if (Flavour.tabs.any { it !in hidden }) tc.hiddenTabs = hidden
            },
            visible = { tab in Flavour.tabs && Flavour.tabs.size > 1 },
        )
        return SettingsPage(
            HOME, s(R.string.ts_home_tabs), org.fossify.commons.R.drawable.plenty_ic_home, s(R.string.ts_home_tabs_desc), listOf(
                SettingsSection(
                    s(R.string.ts_tabs_label), listOf(
                        tabToggle(R.string.ts_show_calls_tab, TalkTab.CALLS),
                    ) + (if (Texting.available) listOf(tabToggle(R.string.ts_show_messages_tab, TalkTab.MESSAGES)) else emptyList()) + listOf(
                        tabToggle(R.string.ts_show_contacts_tab, TalkTab.CONTACTS),
                        SettingsRow.Note(s(R.string.ts_tabs_info)),
                        SettingsRow.Choice(
                            title = s(R.string.ts_open_on),
                            options = {
                                tc.shownTabs.map<TalkTab, Pair<TalkTab?, String>> { it to s(it.label) } + (null to s(R.string.ts_last_used))
                            },
                            get = { tc.startTab?.takeIf { it in tc.shownTabs } },
                            set = { tc.startTab = it },
                            visible = { tc.shownTabs.size > 1 },
                        ),
                        SettingsRow.Choice(
                            title = s(R.string.ts_tap_contact),
                            info = s(R.string.ts_tap_contact_info),
                            options = { listOf(ON_CLICK_CALL_CONTACT to s(R.string.ts_tap_call), ON_CLICK_VIEW_CONTACT to s(R.string.ts_tap_view)) },
                            get = { if (baseConfig.onContactClick == ON_CLICK_CALL_CONTACT) ON_CLICK_CALL_CONTACT else ON_CLICK_VIEW_CONTACT },
                            set = { baseConfig.onContactClick = it },
                            visible = { Flavour.calls },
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
                    s(R.string.ts_default_label), listOf(
                        SettingsRow.Action(s(R.string.ts_default_phone), s(R.string.ts_default_info), value = {
                            s(if (isDefaultDialer()) R.string.ts_default_yes else R.string.ts_default_no)
                        }) { if (!isDefaultDialer()) launchSetDefaultDialerIntent() else openDefaultApps() },
                    )
                ),
                SettingsSection(
                    s(R.string.ts_calls_label), listOf(
                        SettingsRow.Page(s(R.string.ts_voicemail), org.fossify.commons.R.drawable.plenty_ic_call, VOICEMAIL),
                        SettingsRow.Toggle(s(R.string.ts_show_needs_you), s(R.string.ts_show_needs_you_info), { talkConfig.showNeedsYou }, { talkConfig.showNeedsYou = it }),
                        SettingsRow.Toggle(s(R.string.ts_group_calls), s(R.string.ts_group_calls_info), { pc.groupSubsequentCalls }, { pc.groupSubsequentCalls = it }),
                        SettingsRow.Toggle(s(R.string.ts_ask_before_calling), s(R.string.ts_ask_before_calling_info), { pc.showCallConfirmation }, { pc.showCallConfirmation = it }),
                        SettingsRow.Toggle(s(R.string.ts_screen_off_near_ear), s(R.string.ts_screen_off_near_ear_info), { !pc.disableProximitySensor }, { pc.disableProximitySensor = !it }),
                        SettingsRow.Toggle(s(R.string.ts_tap_to_answer), s(R.string.ts_tap_to_answer_info), { pc.disableSwipeToAnswer }, { pc.disableSwipeToAnswer = it }),
                        SettingsRow.Toggle(s(R.string.ts_full_screen_calls), s(R.string.ts_full_screen_calls_info), { pc.alwaysShowFullscreen }, { pc.alwaysShowFullscreen = it }),
                        SettingsRow.Action(s(R.string.ts_calling_accounts), visible = { canLaunchAccountsConfiguration() }) { launchAccountsConfiguration() },
                        SettingsRow.Action(s(R.string.ts_clear_calls), s(R.string.ts_clear_calls_info), danger = true) {
                            org.fossify.commons.dialogs.ConfirmationDialog(this, getString(R.string.ts_clear_calls_sure, org.plentysoftware.bin.PlentyBin.DAYS)) {
                                // the whole history goes to the recycle bin as one entry first, so it can come back
                                RecentsHelper(this).getRecentCalls(queryLimit = Int.MAX_VALUE) { calls ->
                                    org.plentysoftware.talk.bin.CallBin.keepAll(this, calls)
                                    RecentsHelper(this).removeAllRecentCalls(this) {
                                        runOnUiThread {
                                            toast(R.string.ts_calls_cleared)
                                            org.plentysoftware.bin.PlentyBin.tellIfPending(this)
                                        }
                                    }
                                }
                            }
                        },
                    )
                ),
                SettingsSection(
                    s(R.string.ts_dialpad_label), listOf(
                        SettingsRow.Page(s(R.string.ts_speed_dial), org.fossify.commons.R.drawable.plenty_ic_call, SPEED_DIAL,
                            summary = { pc.getSpeedDialValues().count { it.isValid() }.takeIf { it > 0 }?.toString() }),
                        SettingsRow.Toggle(s(R.string.ts_open_dialpad), null, { pc.openDialPadAtLaunch }, { pc.openDialPadAtLaunch = it }),
                        SettingsRow.Toggle(s(R.string.ts_hide_dialpad_numbers), s(R.string.ts_hide_dialpad_numbers_info), { pc.hideDialpadNumbers }, { pc.hideDialpadNumbers = it }),
                        SettingsRow.Toggle(s(R.string.ts_dialpad_vibrate), null, { pc.dialpadVibration }, { pc.dialpadVibration = it }),
                        SettingsRow.Toggle(s(R.string.ts_dialpad_tones), null, { pc.dialpadBeeps }, { pc.dialpadBeeps = it }),
                    )
                ),
                SettingsSection(null, listOf(SettingsRow.Note(s(R.string.ts_no_recording)), SettingsRow.Note(s(R.string.ts_call_note_tip)))),
            )
        )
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
                        SettingsRow.Toggle(s(R.string.ts_surname_first), s(R.string.ts_surname_first_info), { baseConfig.startNameWithSurname }, { baseConfig.startNameWithSurname = it }),
                        SettingsRow.Toggle(s(R.string.ts_format_numbers), s(R.string.ts_format_numbers_info), { baseConfig.formatPhoneNumbers }, { baseConfig.formatPhoneNumbers = it }),
                    )
                ),
                SettingsSection(
                    s(R.string.ts_people_label), listOf(
                        SettingsRow.Action(s(R.string.ts_emergency), s(R.string.ts_emergency_info), icon = org.fossify.commons.R.drawable.plenty_ic_person) {
                            org.plentysoftware.talk.contacts.Emergency.open(it)
                        },
                        SettingsRow.Action(s(R.string.ts_birthdays), s(R.string.ts_birthdays_info), icon = org.fossify.commons.R.drawable.plenty_ic_person) {
                            org.plentysoftware.talk.contacts.Birthdays.showInCalendar(it)
                        },
                        SettingsRow.Action(s(R.string.ts_find_duplicates), s(R.string.ts_find_duplicates_info), icon = org.fossify.commons.R.drawable.plenty_ic_person) {
                            org.plentysoftware.talk.contacts.Duplicates.open(it)
                        },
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

    // ------------------------------------------------------------------ Blocking

    /** Blocked numbers come from Android's own list (shared by every app), read in the background. */
    private var blocked: List<org.fossify.commons.models.BlockedNumber>? = null

    private fun loadBlocked() {
        org.fossify.commons.helpers.ensureBackgroundThread {
            val list = try {
                getBlockedNumbers()
            } catch (_: Exception) {
                arrayListOf()
            }
            runOnUiThread {
                blocked = list
                if (!isDestroyed) screen.draw()
            }
        }
    }

    private fun blocking(): SettingsPage {
        val list = blocked ?: emptyList<org.fossify.commons.models.BlockedNumber>().also { loadBlocked() }
        val canBlock = isDefaultDialer() || Texting.isDefaultTexting(this)
        return SettingsPage(
            BLOCKING, s(R.string.ts_blocking), org.fossify.commons.R.drawable.plenty_ic_block, s(R.string.ts_blocking_desc), listOfNotNull(
                SettingsSection(
                    s(R.string.ts_blocked_numbers), listOf<SettingsRow>(
                        SettingsRow.Note(s(R.string.ts_blocked_need_default)).takeIf { !canBlock } ?: SettingsRow.Action(
                            s(R.string.ts_block_number), s(R.string.ts_blocked_numbers_info), icon = org.fossify.commons.R.drawable.plenty_ic_block,
                        ) { a ->
                            org.plentysoftware.ui.PlentyDialogs.ask(a, s(R.string.ts_block_number), s(R.string.ts_block_hint)) { number ->
                                org.fossify.commons.helpers.ensureBackgroundThread {
                                    addBlockedNumber(number)
                                    runOnUiThread { loadBlocked() }
                                }
                            }
                        },
                        SettingsRow.Toggle(s(R.string.ts_block_unknown), s(R.string.ts_block_unknown_info), { baseConfig.blockUnknownNumbers }, { baseConfig.blockUnknownNumbers = it }, visible = { canBlock }),
                        SettingsRow.Toggle(s(R.string.ts_block_hidden), s(R.string.ts_block_hidden_info), { baseConfig.blockHiddenNumbers }, { baseConfig.blockHiddenNumbers = it }, visible = { canBlock }),
                        SettingsRow.Toggle(
                            s(R.string.ts_silence_unknown), s(R.string.ts_silence_unknown_info),
                            { org.plentysoftware.talk.calls.CallExtras.silenceUnknown(this) }, { org.plentysoftware.talk.calls.CallExtras.setSilenceUnknown(this, it) },
                            visible = { Flavour.calls && isDefaultDialer() && isQPlus() },
                        ),
                    ) + list.map { b ->
                        SettingsRow.Action(b.contactName?.let { "$it · ${b.number}" } ?: b.number, value = { s(R.string.ts_unblock) }) { a ->
                            org.plentysoftware.ui.PlentyDialogs.show(a, s(R.string.ts_unblock), getString(R.string.ts_unblock_sure, b.number), s(R.string.ts_unblock), {
                                org.fossify.commons.helpers.ensureBackgroundThread {
                                    deleteBlockedNumber(b.number)
                                    runOnUiThread { loadBlocked() }
                                }
                            }, s(org.fossify.commons.R.string.cancel))
                        }
                    }
                ),
                Texting.blockingSection(this) { screen.draw() },
            )
        )
    }

    // ------------------------------------------------------------------ Privacy and security

    private fun privacy(): SettingsPage = SharedPages.privacy(this, redraw = { screen.draw() })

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
            ACCOUNTS, s(R.string.ts_accounts), org.fossify.commons.R.drawable.plenty_ic_person, s(R.string.ts_accounts_desc), listOf(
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
                            else getString(R.string.tb_last, org.plentysoftware.ui.PlentyUi.ago(this@TalkSettingsActivity, it))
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
                    org.plentysoftware.share.PlentyBackupLock.row(this) { screen.draw() },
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

    /**
     * Your data (agreed 6 Dec 2026): Choose what to export / import with a tick box each for call history, texts,
     * contacts and settings (the settings file lives here now, not in Advanced), Move your data with its warning,
     * then the contacts' own automatic copy.
     */
    private fun data(): SettingsPage {
        val cc = contactsConfig
        return SettingsPage(
            DATA, s(R.string.ts_data), org.fossify.commons.R.drawable.plenty_ic_data, s(R.string.ts_data_desc),
            SharedPages.dataSections(this) + listOf(
                SettingsSection(
                    s(R.string.ts_contacts_copy_label), listOf(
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
                        SettingsRow.Note(s(R.string.ts_contacts_copy_note)),
                    )
                ),
            )
        )
    }

    // ------------------------------------------------------------------ Notifications and permissions

    private fun notifications(): SettingsPage = SharedPages.notifications(
        this, NOTIFICATIONS, s(R.string.ts_notifications_desc),
        listOfNotNull(Texting.notificationSection(this) { screen.draw() }) + listOfNotNull(
            if (Flavour.calls) SettingsSection(
                s(R.string.ts_calls), listOf(SettingsRow.Note(s(R.string.ts_ringtone_note)))
            ) else null,
        )
    )

    /** Default apps and what Android lets this app use, together (agreed 6 Dec 2026: its own section, never in Notifications). */
    private fun permissionRows(): List<SettingsRow> = listOfNotNull(
        if (Flavour.calls) SettingsRow.Action(s(R.string.ts_default_phone), s(R.string.ts_default_info), value = {
            s(if (isDefaultDialer()) R.string.ts_default_yes else R.string.ts_default_no)
        }, icon = org.fossify.commons.R.drawable.plenty_ic_call) { if (!isDefaultDialer()) launchSetDefaultDialerIntent() else openDefaultApps() } else null,
        Texting.defaultRow(this),
        org.plentysoftware.ui.DefaultAppGuide.row(this@TalkSettingsActivity, org.plentysoftware.ui.DefaultAppGuide.CONTACTS),
    )

    private fun importCallHistory(uri: Uri) {
        try {
            // a call history is a few megabytes at most: a huge file is the wrong file (and would run out of memory)
            val json = org.plentysoftware.share.PlentyProtect.openInput(this, uri).use { input ->
                val bytes = input.readNBytesCompat(MAX_IMPORT + 1)
                if (bytes.size > MAX_IMPORT) {
                    toast(org.fossify.commons.R.string.invalid_file_format)
                    return
                }
                String(bytes, Charsets.UTF_8)
            }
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
            org.plentysoftware.share.PlentyProtect.openOutput(this, uri).use { it.write(Json.encodeToString(recents).toByteArray()) }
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
                exportWithPassword(file.name) { name -> Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    type = if (name.endsWith(org.plentysoftware.share.PlentyProtect.SUFFIX)) "application/octet-stream" else "text/x-vcard"
                    putExtra(Intent.EXTRA_TITLE, name)
                    addCategory(Intent.CATEGORY_OPENABLE)
                    try {
                        startActivityForResult(this, PICK_EXPORT_FILE_INTENT)
                    } catch (_: ActivityNotFoundException) {
                        toast(org.fossify.commons.R.string.no_app_found)
                    } catch (e: Exception) {
                        showErrorToast(e)
                    } }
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
                    // closing it is what writes a password-protected file
                    try {
                        outputStream?.close()
                    } catch (_: Exception) {
                    }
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
        if (requestCode == org.fossify.commons.helpers.REQUEST_CODE_SET_DEFAULT_DIALER) {
            if (resultCode != Activity.RESULT_OK) org.plentysoftware.ui.DefaultAppGuide.afterAsking(this, org.plentysoftware.ui.DefaultAppGuide.PHONE)
            screen.draw()
            return
        }
        if (Texting.onDefaultAnswer(this, requestCode)) {
            screen.draw()
            return
        }
        if (Texting.onResult(this, requestCode, resultCode, resultData) { screen.draw() }) return
        val uri = resultData?.data
        if (resultCode != Activity.RESULT_OK || uri == null) {
            return
        }
        if (requestCode == PICK_IMPORT_SOURCE_INTENT) {
            org.plentysoftware.share.PlentyProtect.prepareImport(this, uri) { tryImportContactsFromFile(uri) {} }
        } else if (requestCode == PICK_EXPORT_FILE_INTENT) {
            try {
                org.plentysoftware.share.PlentyProtect.expect(uri, exportPassword)
                exportPassword = null
                exportContactsTo(ignoredExportContactSources, org.plentysoftware.share.PlentyProtect.openOutput(this, uri))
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
            SettingsSection(
                s(R.string.ts_made_by_label), listOf(
                    SettingsRow.Action(s(R.string.ts_made_by), value = { "Plenty Software" }) { openLink(it, "https://apps.plentysoftware.org") },
                    SettingsRow.Action(s(R.string.ts_website), value = { "apps.plentysoftware.org" }) { openLink(it, "https://apps.plentysoftware.org") },
                    SettingsRow.Action(s(R.string.ts_support_email), value = { SharedPages.SUPPORT_EMAIL }) { SharedPages.sendFeedback(it) },
                    SettingsRow.Action(s(R.string.ts_privacy_policy), value = { s(R.string.ts_privacy_policy_value) }) { openLink(it, "$REPO/blob/main/SECURITY.md") },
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

    /** Android's default apps page (the phone app row when Talk already is it: a tap always does something). */
    private fun openDefaultApps() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        } catch (_: Exception) {
        }
    }

    private fun openAppInfo(activity: Activity) {
        try {
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        } catch (_: Exception) {
        }
    }

    companion object {
        const val EXTRA_IMPORT = "talk_import"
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
        const val SPEED_DIAL = "speed_dial"
        const val GROUPS = "groups"
        const val NOTIFICATIONS = "notifications"
        const val VOICEMAIL = "voicemail"
        private const val DAVX_TYPE = "bitfire.at.davdroid"
        private const val DAVX_PACKAGE = "at.bitfire.davdroid"
        private const val REPO = "https://github.com/plentysoftware/plenty-talk"
        private const val PICK_IMPORT_SOURCE_INTENT = 1
        private const val PICK_EXPORT_FILE_INTENT = 2
        private const val MAX_IMPORT = 64 * 1024 * 1024
    }

    /** Up to [limit] bytes of the stream (the whole of it if it's shorter). */
    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        while (out.size() < limit) {
            val n = read(buf, 0, minOf(buf.size, limit - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
