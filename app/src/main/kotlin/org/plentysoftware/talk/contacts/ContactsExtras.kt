package org.plentysoftware.talk.contacts

import android.app.Activity
import android.content.Intent
import android.net.Uri
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.contacts.Contact
import org.fossify.contacts.plenty.EmergencyGroup
import org.fossify.phone.R
import org.fossify.phone.activities.SimpleActivity
import org.plentysoftware.ui.PlentyChoice
import org.plentysoftware.ui.PlentyDialogs
import org.plentysoftware.ui.choose

/** Your emergency contacts: call one in a tap, add someone, or open the phone's own emergency information. */
object Emergency {
    fun open(activity: Activity) {
        EmergencyGroup.members(activity) { people ->
            activity.runOnUiThread {
                if (activity.isDestroyed) return@runOnUiThread
                val choices = people.map { c ->
                    val number = c.phoneNumbers.firstOrNull()?.value
                    PlentyChoice("✱ " + c.getNameToDisplay(), number?.let { activity.getString(R.string.ts_emergency_call, it) }) {
                        if (number != null) try {
                            activity.startActivity(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)).setPackage(activity.packageName))
                        } catch (_: Exception) {
                            activity.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
                        }
                    }
                } + listOfNotNull(
                    (activity as? SimpleActivity)?.let { a -> PlentyChoice(activity.getString(R.string.ts_emergency_add)) { add(a) } },
                    PlentyChoice(activity.getString(R.string.ts_emergency_phone_info), activity.getString(R.string.ts_emergency_phone_info_info)) {
                        EmergencyGroup.openPhoneInfo(activity)
                    },
                )
                PlentyDialogs.choose(activity, activity.getString(R.string.ts_emergency), activity.getString(if (people.isEmpty()) R.string.ts_emergency_none else R.string.ts_emergency_intro), choices)
            }
        }
    }

    private fun add(activity: SimpleActivity) {
        ContactsHelper(activity).getContacts(getAll = true, showOnlyContactsWithNumbers = true) { contacts ->
            activity.runOnUiThread {
                if (activity.isDestroyed) return@runOnUiThread
                org.fossify.phone.dialogs.SelectContactDialog(activity, contacts.filter { !EmergencyGroup.isIn(it) }.sorted()) { c ->
                    EmergencyGroup.set(activity, c, true) { ok ->
                        activity.runOnUiThread {
                            if (ok) EmergencyGroup.offerPhoneInfo(activity) else activity.toast(org.fossify.commons.R.string.unknown_error_occurred)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Birthdays in Plenty Calendar. Calendars read birthdays straight from your contacts, so there's nothing to copy:
 * this opens Plenty Calendar and says where to turn them on (or where to get it).
 */
object Birthdays {
    private val CALENDARS = listOf("org.plentysoftware.calendar", "org.plentysoftware.calendar.debug")

    fun showInCalendar(activity: Activity) {
        val app = CALENDARS.firstOrNull { activity.packageManager.getLaunchIntentForPackage(it) != null }
        if (app == null) {
            PlentyDialogs.show(activity, activity.getString(R.string.ts_birthdays), activity.getString(R.string.ts_birthdays_get), activity.getString(R.string.ts_birthdays_get_button), {
                try {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://apps.plentysoftware.org")))
                } catch (_: Exception) {
                }
            }, activity.getString(org.fossify.commons.R.string.cancel))
            return
        }
        PlentyDialogs.show(activity, activity.getString(R.string.ts_birthdays), activity.getString(R.string.ts_birthdays_how), activity.getString(R.string.ts_birthdays_open), {
            activity.packageManager.getLaunchIntentForPackage(app)?.let { activity.startActivity(it) }
        }, activity.getString(org.fossify.commons.R.string.cancel))
    }
}

/**
 * Find duplicates: contacts with the same name, or sharing a phone number or email. Merging keeps one, copies every
 * number, email and address the others had into it, and puts the others in the recycle bin (so it can be undone).
 */
object Duplicates {
    private fun key(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    fun find(contacts: List<Contact>): List<List<Contact>> {
        val parent = HashMap<Int, Int>()
        fun root(x: Int): Int {
            var r = x
            while (parent[r] != null && parent[r] != r) r = parent[r]!!
            return r
        }
        fun join(a: Int, b: Int) {
            val ra = root(a)
            val rb = root(b)
            if (ra != rb) parent[ra] = rb
        }
        val byKey = HashMap<String, Int>()
        contacts.forEachIndexed { i, c ->
            parent[i] = i
            val keys = listOfNotNull(key(c.getNameToDisplay()).takeIf { it.length >= 3 }?.let { "n:$it" }) +
                c.phoneNumbers.map { "p:" + it.value.filter { d -> d.isDigit() }.takeLast(9) }.filter { it.length >= 9 } +
                c.emails.map { "e:" + it.value.trim().lowercase() }.filter { it.length > 4 }
            keys.forEach { k -> byKey[k]?.let { join(i, it) } ?: run { byKey[k] = i } }
        }
        return contacts.indices.groupBy { root(it) }.values.filter { it.size > 1 }.map { g -> g.map { contacts[it] } }
            .sortedBy { it.first().getNameToDisplay().lowercase() }
    }

    fun open(activity: Activity) {
        activity.toast(org.fossify.commons.R.string.loading)
        // this phone's and account contacts (not private ones), each as it's stored
        ContactsHelper(activity).getContacts(getAll = true, gettingDuplicates = true, showOnlyContactsWithNumbers = false) { all ->
            ensureBackgroundThread {
                val groups = find(all.filter { !it.isPrivate() })
                activity.runOnUiThread {
                    if (activity.isDestroyed) return@runOnUiThread
                    if (groups.isEmpty()) {
                        PlentyDialogs.show(activity, activity.getString(R.string.ts_find_duplicates), activity.getString(R.string.ts_duplicates_none), activity.getString(org.fossify.commons.R.string.ok), {})
                        return@runOnUiThread
                    }
                    PlentyDialogs.choose(activity, activity.getString(R.string.ts_find_duplicates), activity.getString(R.string.ts_duplicates_found, groups.size), groups.map { g ->
                        PlentyChoice("${g.first().getNameToDisplay()} (${g.size})", g.map { it.source.ifEmpty { activity.getString(R.string.ts_this_phone) } }.distinct().joinToString(", ")) {
                            chooseKeep(activity, g)
                        }
                    })
                }
            }
        }
    }

    private fun chooseKeep(activity: Activity, group: List<Contact>) {
        PlentyDialogs.choose(activity, activity.getString(R.string.ts_duplicates_keep), activity.getString(R.string.ts_duplicates_keep_info), group.map { c ->
            val numbers = c.phoneNumbers.joinToString(", ") { it.value }
            PlentyChoice(c.getNameToDisplay(), listOf(c.source.ifEmpty { activity.getString(R.string.ts_this_phone) }, numbers).filter { it.isNotBlank() }.joinToString(" · ")) {
                merge(activity, c, group.filter { it != c })
            }
        })
    }

    private fun merge(activity: Activity, keep: Contact, others: List<Contact>) {
        ensureBackgroundThread {
            val ok = try {
                val helper = ContactsHelper(activity)
                val full = helper.getContactWithId(keep.id, false) ?: keep
                others.forEach { o ->
                    o.phoneNumbers.forEach { n -> if (full.phoneNumbers.none { it.value.filter(Char::isDigit).takeLast(9) == n.value.filter(Char::isDigit).takeLast(9) }) full.phoneNumbers.add(n) }
                    o.emails.forEach { e -> if (full.emails.none { it.value.equals(e.value, true) }) full.emails.add(e) }
                    o.addresses.forEach { a -> if (full.addresses.none { it.value.equals(a.value, true) }) full.addresses.add(a) }
                    if (full.notes.isBlank() && o.notes.isNotBlank()) full.notes = o.notes
                    if (full.organization.isEmpty() && !o.organization.isEmpty()) full.organization = o.organization
                }
                helper.updateContact(full, org.fossify.commons.helpers.PHOTO_UNCHANGED) && helper.deleteContacts(ArrayList(others))
            } catch (_: Exception) {
                false
            }
            activity.runOnUiThread {
                activity.toast(if (ok) R.string.ts_duplicates_merged else org.fossify.commons.R.string.unknown_error_occurred)
            }
        }
    }
}
