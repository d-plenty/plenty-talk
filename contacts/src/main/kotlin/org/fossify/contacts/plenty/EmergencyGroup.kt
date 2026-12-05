package org.fossify.contacts.plenty

import android.app.Activity
import android.content.Context
import android.content.Intent
import org.fossify.commons.extensions.toast
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.contacts.Contact
import org.fossify.contacts.R

/**
 * Emergency contacts (6 Dec 2026): the people to call if something happens to you. They're a contact group called
 * "Emergency contacts", so they're the same in Talk, Phone and Contacts and travel with your contacts (DAVx⁵, Plenty
 * Connect, a backup). They carry a red asterisk wherever a name is shown.
 *
 * Android's lock screen shows only its own emergency information (Settings, Safety and emergency): no other app can
 * add people there, so after marking someone Talk offers to open it, to add them there too.
 */
object EmergencyGroup {
    const val TITLE = "Emergency contacts"
    private const val RED = 0xFFD32F2F.toInt()

    fun isIn(contact: Contact) = contact.groups.any { it.title.trim().equals(TITLE, ignoreCase = true) }

    /** The name with a red asterisk after it (spoken as "emergency contact"). */
    fun mark(name: CharSequence): CharSequence {
        val out = SpannableStringBuilder(name).append("  ")
        val start = out.length
        out.append("✱")
        out.setSpan(ForegroundColorSpan(RED), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        out.setSpan(StyleSpan(android.graphics.Typeface.BOLD), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return out
    }

    /** Adds [contact] to (or takes them out of) the group in their own account, making the group there if needed. */
    fun set(context: Context, contact: Contact, on: Boolean, done: (Boolean) -> Unit) = ensureBackgroundThread {
        val ok = try {
            val helper = ContactsHelper(context)
            val groups = helper.getStoredGroupsSync().filter { it.title.trim().equals(TITLE, ignoreCase = true) }
            if (on) {
                val inAccount = groups.firstOrNull { g -> g.id != null && helperGroupAccount(context, g.id!!) == contact.source }
                val group = inAccount ?: run {
                    val type = helper.getDeviceContactSources().firstOrNull { it.name == contact.source }?.type ?: ""
                    helper.createNewGroup(TITLE, contact.source, type)
                }
                val id = group?.id
                if (id != null) {
                    helper.addContactsToGroup(arrayListOf(contact), id)
                    true
                } else {
                    false
                }
            } else {
                contact.groups.filter { it.title.trim().equals(TITLE, ignoreCase = true) }.mapNotNull { it.id }.forEach { id ->
                    helper.removeContactsFromGroup(arrayListOf(contact), id)
                }
                true
            }
        } catch (_: Exception) {
            false
        }
        done(ok)
    }

    /** Which account a system contact group belongs to ("" for this phone's own or app-only groups). */
    private fun helperGroupAccount(context: Context, groupId: Long): String = try {
        context.contentResolver.query(
            android.provider.ContactsContract.Groups.CONTENT_URI, arrayOf(android.provider.ContactsContract.Groups.ACCOUNT_NAME),
            "${android.provider.ContactsContract.Groups._ID} = ?", arrayOf(groupId.toString()), null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) ?: "" else null }
    } catch (_: Exception) {
        null
    } ?: ""

    /** Everyone in the group, read away from the main thread. */
    fun members(context: Context, then: (List<Contact>) -> Unit) {
        ContactsHelper(context).getContacts(getAll = true, showOnlyContactsWithNumbers = false) { all ->
            then(all.filter { isIn(it) }.distinctBy { it.contactId }.sortedBy { it.getNameToDisplay().lowercase() })
        }
    }

    /** Android's own emergency information (what the lock screen shows), if this phone has it. */
    fun openPhoneInfo(activity: Activity): Boolean {
        val tries = listOf(
            Intent("android.settings.EDIT_EMERGENCY_INFO"),
            Intent("android.telephony.action.EMERGENCY_ASSISTANCE"),
            Intent(android.provider.Settings.ACTION_SETTINGS),
        )
        for (i in tries) {
            try {
                activity.startActivity(i)
                return i.action != android.provider.Settings.ACTION_SETTINGS
            } catch (_: Exception) {
            }
        }
        return false
    }

    /** After marking someone: offers to add them to the lock screen's emergency information too. */
    fun offerPhoneInfo(activity: Activity) {
        org.plentysoftware.ui.PlentyDialogs.show(
            activity, activity.getString(R.string.plenty_emergency_lock_title), activity.getString(R.string.plenty_emergency_lock_text),
            activity.getString(R.string.plenty_emergency_lock_open), { openPhoneInfo(activity) },
            activity.getString(R.string.plenty_not_now),
        )
    }

    /** Calls and texts with this person, together, newest first (Plenty Talk's timeline screen). */
    fun openTimeline(activity: Activity, contact: Contact) {
        val numbers = contact.phoneNumbers.map { it.normalizedNumber.ifEmpty { it.value } }.filter { it.isNotBlank() }
        if (numbers.isEmpty()) {
            activity.toast(R.string.plenty_timeline_no_numbers)
            return
        }
        try {
            activity.startActivity(
                Intent().setClassName(activity.packageName, "org.plentysoftware.talk.TimelineActivity")
                    .putExtra("name", contact.getNameToDisplay())
                    .putExtra("numbers", numbers.toTypedArray())
            )
        } catch (_: Exception) {
        }
    }
}
