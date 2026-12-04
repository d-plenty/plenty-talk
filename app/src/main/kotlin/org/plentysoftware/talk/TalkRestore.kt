package org.plentysoftware.talk

import android.content.ContentValues
import android.content.Context
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds
import android.provider.Telephony
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.fossify.commons.extensions.contactsDB
import org.fossify.commons.extensions.getEmptyContact
import org.fossify.commons.extensions.groupsDB
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.extensions.normalizePhoneNumber
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.FIRST_CONTACT_ID
import org.fossify.commons.helpers.PERMISSION_READ_CALL_LOG
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.PERMISSION_READ_SMS
import org.fossify.commons.helpers.PERMISSION_WRITE_CALL_LOG
import org.fossify.commons.helpers.PERMISSION_WRITE_CONTACTS
import org.fossify.commons.helpers.SMT_PRIVATE
import org.fossify.commons.helpers.getEmptyLocalContact
import org.fossify.commons.models.PhoneNumber
import org.fossify.commons.models.contacts.Address
import org.fossify.commons.models.contacts.Contact
import org.fossify.commons.models.contacts.Email
import org.fossify.commons.models.contacts.Event
import org.fossify.commons.models.contacts.Group
import org.fossify.commons.models.contacts.LocalContact
import org.fossify.commons.models.contacts.Organization
import org.plentysoftware.connect.ConnectClient
import org.plentysoftware.connect.ConnectPull
import org.plentysoftware.connect.ConnectRestore
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Your own contacts, calls and texts back after a reinstall, the new app ID or a new phone (Plenty Connect 0.11,
 * [ConnectRestore]). Each kind is its own restore, so one that can't run yet (no permission to write the call log,
 * not the default texting app) runs later, when it can, without holding up the others.
 *
 * Nothing is ever doubled, deleted or overwritten here. A contact, call or text that's still on the phone (Android
 * keeps contacts, the call log and texts through an uninstall) is matched and only renamed on the server. Only what
 * isn't on the phone any more is made again.
 */
object TalkRestore {
    /** Runs every restore that can run now. Call from a background thread, before anything is sent. */
    fun run(context: Context, client: ConnectClient) {
        val apps = apps(context)
        if (apps.isEmpty()) return
        try {
            client.hello() // where things can come back from (the server says, 0.11)
        } catch (e: ConnectClient.ConnectException) {
            if (e.code == "unreachable") throw e
        } catch (_: Exception) {
        }
        for (app in apps) {
            try {
                // the phone's contacts read first: if they can't be, nothing is restored (or marked done) this time
                if (app is Contacts && ConnectRestore.needed(context, client, app)) app.prepare()
                ConnectRestore.run(context, client, app)
            } catch (e: Exception) {
                // the server being away: the sync reports it; anything else: tried again next sync
                if (e is ConnectClient.ConnectException && e.code == "unreachable") throw e
            }
        }
    }

    /** The restores that can run now: each kind this app syncs, sends, and may both read and write. */
    internal fun apps(context: Context): List<ConnectRestore.App> = listOfNotNull(
        Contacts(context).takeIf {
            org.plentysoftware.connect.Connect.sends(context, TalkSync.CONTACTS) &&
                context.hasPermission(PERMISSION_READ_CONTACTS) && context.hasPermission(PERMISSION_WRITE_CONTACTS)
        },
        Calls(context).takeIf {
            Flavour.calls && org.plentysoftware.connect.Connect.sends(context, TalkSync.CALLS) &&
                context.hasPermission(PERMISSION_READ_CALL_LOG) && context.hasPermission(PERMISSION_WRITE_CALL_LOG)
        },
        Texts(context).takeIf {
            org.plentysoftware.talk.texting.Texting.available && org.plentysoftware.connect.Connect.sends(context, TalkSync.MESSAGES) &&
                context.hasPermission(PERMISSION_READ_SMS) && isDefaultTexting(context)
        },
    )

    private fun isDefaultTexting(context: Context) = try {
        Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
    } catch (_: Exception) {
        false
    }

    // ------------------------------------------------------------------ reading the data

    internal fun JsonObject.str(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
    internal fun JsonObject.objects(key: String) = (this[key] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
    internal fun JsonObject.strings(key: String) = (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()

    /** "given family" from a contact's name, whichever way it was written (an object, or just a string). */
    internal fun names(d: JsonObject): Pair<String, String> {
        val n = d["name"]
        val obj = n as? JsonObject
        val given = obj?.str("given").orEmpty()
        val family = obj?.str("family").orEmpty()
        if (given.isNotBlank() || family.isNotBlank()) return given to family
        val display = (obj?.str("display") ?: (n as? JsonPrimitive)?.contentOrNull).orEmpty().trim()
        if (display.isEmpty()) return "" to ""
        return if (' ' in display) display.substringBeforeLast(' ') to display.substringAfterLast(' ') else display to ""
    }

    /** What makes two contacts the same one: the name and the phone numbers (or emails, if there are no numbers). */
    internal fun key(given: String, family: String, numbers: List<String>, emails: List<String>): String {
        val name = listOf(given, family).joinToString(" ") { it.trim() }.trim().lowercase()
        val nums = numbers.map { digits(it) }.filter { it.isNotEmpty() }.sorted()
        val ids = if (nums.isNotEmpty()) nums else emails.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.sorted()
        return name + "\u0000" + ids.joinToString(",")
    }

    /** A number's digits, the last nine (so "0400 111 222" and "+61 400 111 222" are the same number). */
    internal fun digits(number: String) = number.filter { it.isDigit() }.takeLast(9)

    internal fun phoneTypeOf(type: String) = when (type) {
        "mobile" -> CommonDataKinds.Phone.TYPE_MOBILE to ""
        "home" -> CommonDataKinds.Phone.TYPE_HOME to ""
        "work" -> CommonDataKinds.Phone.TYPE_WORK to ""
        "main" -> CommonDataKinds.Phone.TYPE_MAIN to ""
        "other", "" -> CommonDataKinds.Phone.TYPE_OTHER to ""
        else -> CommonDataKinds.BaseTypes.TYPE_CUSTOM to type
    }

    /** Emails and addresses: home 1, work 2, other 3, your own label 0 (see [TalkRecords.kindType]). */
    internal fun kindTypeOf(type: String) = when (type) {
        "home" -> 1 to ""
        "work" -> 2 to ""
        "other", "" -> 3 to ""
        else -> 0 to type
    }

    internal fun callTypeOf(type: String) = when (type) {
        "outgoing" -> CallLog.Calls.OUTGOING_TYPE
        "missed" -> CallLog.Calls.MISSED_TYPE
        "rejected" -> CallLog.Calls.REJECTED_TYPE
        "blocked" -> CallLog.Calls.BLOCKED_TYPE
        "voicemail" -> CallLog.Calls.VOICEMAIL_TYPE
        else -> CallLog.Calls.INCOMING_TYPE
    }

    // ------------------------------------------------------------------ contacts

    /** Contacts ("contacts"): your groups first (their sharing comes back), then each contact. */
    class Contacts(private val context: Context) : ConnectRestore.App {
        override val collections = listOf(TalkSync.CONTACTS)

        /** What's on the phone now: the match key → the contact's id. Read once, kept up to date as things are made. */
        private val here: HashMap<String, String> by lazy { read() }
        private val ids: HashSet<String> by lazy { HashSet(here.values) }
        private val made = HashSet<String>()

        /** Reads the phone's contacts now (throws if they can't be read), so no restore is lost to a slow read. */
        fun prepare() {
            here.size
        }

        private fun read(): HashMap<String, String> {
            var all: List<Contact> = emptyList()
            val latch = CountDownLatch(1)
            ContactsHelper(context).getContacts(getAll = true, showOnlyContactsWithNumbers = false) {
                all = ArrayList(it)
                latch.countDown()
            }
            // the phone not saying: nothing is matched or made this time (a later sync tries again)
            if (!latch.await(2, TimeUnit.MINUTES)) throw IllegalStateException("contacts couldn't be read")
            val out = HashMap<String, String>()
            for (c in all) {
                val k = key(c.firstName, c.surname, c.phoneNumbers.map { it.value }, c.emails.map { it.value })
                // the first (oldest) of exact copies already on the phone
                if (k !in out) out[k] = c.id.toString()
            }
            return out
        }

        override fun isHere(change: ConnectPull.Change, localId: String): Boolean {
            if (change.data?.str("kind") == "group") return true // a group is only its name: it's here once its contacts are
            return localId in ids || exists(localId)
        }

        private fun exists(localId: String): Boolean {
            val id = localId.toIntOrNull() ?: return false
            if (id >= FIRST_CONTACT_ID) return context.contactsDB.getContactWithId(id) != null
            return context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI, arrayOf(ContactsContract.RawContacts._ID),
                "${ContactsContract.RawContacts._ID} = ? AND ${ContactsContract.RawContacts.DELETED} = 0", arrayOf(id.toString()), null,
            )?.use { it.count > 0 } == true
        }

        override fun restore(change: ConnectPull.Change): String? {
            val d = change.data ?: return null
            if (d.str("kind") == "group") return group(d, change.share)
            val (given, family) = names(d)
            val phones = d.objects("phones").map { it.str("number") }.filter { it.isNotBlank() }
            val emails = d.objects("emails").map { it.str("address") }.filter { it.isNotBlank() }
            if (given.isBlank() && family.isBlank() && phones.isEmpty() && emails.isEmpty()) return null
            val k = key(given, family, phones, emails)
            here[k]?.let { return it }
            // made, but its id not found that way: read the phone again (it's never left made but not moved, or
            // the next sync would send it again under a new name)
            val id = make(d, given, family) ?: read().let { fresh -> here.putAll(fresh); ids.addAll(fresh.values); fresh[k] } ?: return null
            here[k] = id
            made.add(id)
            return id
        }

        /** A group you'd shared: shared the same way again (unless you've already set it on this phone). */
        private fun group(d: JsonObject, share: String): String? {
            val name = d.str("name").ifBlank { return null }
            if (ContactGroups.shareOf(context, name) == org.plentysoftware.share.Sharing.PRIVATE && !ContactGroups.isLocal(context, name) &&
                org.plentysoftware.share.Sharing.isShared(share)
            ) {
                ContactGroups.set(context, name, share, org.plentysoftware.share.ShareSheet.Place.FAMILY)
            }
            return ContactGroups.idOf(name)
        }

        /** Makes the contact: in its own account if that's on this phone, otherwise where new contacts go. */
        private fun make(d: JsonObject, given: String, family: String): String? {
            val sources = ContactsHelper(context).getDeviceContactSources()
            val wanted = d.str("source")
            val fallback = context.getEmptyContact().source
            val source = when {
                wanted.isNotEmpty() && wanted != SMT_PRIVATE && sources.any { it.name == wanted } -> wanted
                fallback != SMT_PRIVATE && sources.any { it.name == fallback } -> fallback
                else -> SMT_PRIVATE
            }
            val phones = ArrayList(d.objects("phones").filter { it.str("number").isNotBlank() }.map {
                val (type, label) = phoneTypeOf(it.str("type"))
                PhoneNumber(it.str("number"), type, label, it.str("number").normalizePhoneNumber())
            })
            val emails = ArrayList(d.objects("emails").filter { it.str("address").isNotBlank() }.map {
                val (type, label) = kindTypeOf(it.str("type"))
                Email(it.str("address"), type, label)
            })
            val addresses = ArrayList(d.objects("addresses").map {
                val (type, label) = kindTypeOf(it.str("type"))
                val parts = listOf(it.str("street"), it.str("city"), it.str("region"), it.str("postcode"), it.str("country")).filter { p -> p.isNotBlank() }
                Address(parts.joinToString(", "), type, label, it.str("country"), it.str("region"), it.str("city"), it.str("postcode"), "", it.str("street"))
            }.filter { it.value.isNotBlank() })
            val birthday = d.str("birthday")
            val events = ArrayList<Event>().apply { if (birthday.isNotBlank()) add(Event(birthday, CommonDataKinds.Event.TYPE_BIRTHDAY)) }
            val org = d.str("org")
            val starred = if ((d["starred"] as? JsonPrimitive)?.booleanOrNull == true) 1 else 0
            val groupTitles = d.strings("groups").filter { it.isNotBlank() }

            if (source == SMT_PRIVATE) {
                val groupIds = groupTitles.map { t ->
                    context.groupsDB.getGroups().firstOrNull { it.title == t }?.id ?: context.groupsDB.insertOrUpdate(Group(null, t))
                }
                val l: LocalContact = getEmptyLocalContact().apply {
                    firstName = given
                    surname = family
                    phoneNumbers = phones
                    this.emails = emails
                    this.addresses = addresses
                    this.events = events
                    company = org.substringBefore(", ")
                    jobPosition = if (", " in org) org.substringAfter(", ") else ""
                    notes = d.str("notes")
                    this.starred = starred
                    this.groups = ArrayList(groupIds)
                }
                return context.contactsDB.insertOrUpdate(l).toInt().takeIf { it > 0 }?.toString()
            }

            val c = context.getEmptyContact().apply {
                this.source = source
                firstName = given
                surname = family
                phoneNumbers = phones
                this.emails = emails
                this.addresses = addresses
                this.events = events
                organization = Organization(org.substringBefore(", "), if (", " in org) org.substringAfter(", ") else "")
                notes = d.str("notes")
                this.starred = starred
            }
            val newest = newestRawId()
            if (!ContactsHelper(context).insertContact(c)) return null
            // the raw contact just made: the newest one in that account (the phone's own storage has no account name)
            return context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI, arrayOf(ContactsContract.RawContacts._ID, ContactsContract.RawContacts.ACCOUNT_NAME),
                "${ContactsContract.RawContacts._ID} > ? AND ${ContactsContract.RawContacts.DELETED} = 0", arrayOf(newest.toString()),
                "${ContactsContract.RawContacts._ID} DESC",
            )?.use { cur ->
                while (cur.moveToNext()) {
                    if ((cur.getString(1) ?: "") == source) return@use cur.getLong(0).toString()
                }
                null
            }
        }

        /** The newest raw contact on the phone now (0 if there are none). */
        private fun newestRawId(): Long = context.contentResolver.query(
            ContactsContract.RawContacts.CONTENT_URI, arrayOf(ContactsContract.RawContacts._ID), null, null,
            "${ContactsContract.RawContacts._ID} DESC",
        )?.use { if (it.moveToFirst()) it.getLong(0) else 0L } ?: 0L

        /** Another phone took it first: only what was made here goes (never a contact that was already on the phone). */
        override fun discard(change: ConnectPull.Change, localId: String) {
            if (localId !in made) return
            made.remove(localId)
            here.values.remove(localId)
            val id = localId.toIntOrNull() ?: return
            if (id >= FIRST_CONTACT_ID) {
                context.contactsDB.deleteContactId(id)
            } else {
                context.contentResolver.delete(
                    ContactsContract.RawContacts.CONTENT_URI, "${ContactsContract.RawContacts._ID} = ?", arrayOf(id.toString()),
                )
            }
        }
    }

    // ------------------------------------------------------------------ calls

    /** The call history ("calls"): a call still in the phone's call log is matched by its number and time. */
    class Calls(private val context: Context) : ConnectRestore.App {
        override val collections = listOf(TalkSync.CALLS)
        private val made = HashSet<String>()

        override fun isHere(change: ConnectPull.Change, localId: String) =
            context.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls._ID), "${CallLog.Calls._ID} = ?", arrayOf(localId), null)
                ?.use { it.count > 0 } == true

        override fun restore(change: ConnectPull.Change): String? {
            val d = change.data ?: return null
            val start = (d["start"] as? JsonPrimitive)?.longOrNull ?: return null
            val number = d.str("number")
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER),
                "${CallLog.Calls.DATE} = ?", arrayOf(start.toString()), null,
            )?.use { c ->
                while (c.moveToNext()) {
                    if (digits(c.getString(1) ?: "") == digits(number)) return c.getLong(0).toString()
                }
            }
            val v = ContentValues().apply {
                put(CallLog.Calls.NUMBER, number)
                put(CallLog.Calls.CACHED_NAME, d.str("name"))
                put(CallLog.Calls.TYPE, callTypeOf(d.str("type")))
                put(CallLog.Calls.DATE, start)
                put(CallLog.Calls.DURATION, (d["duration"] as? JsonPrimitive)?.intOrNull ?: 0)
                put(CallLog.Calls.NEW, 0)
                put(CallLog.Calls.IS_READ, 1)
                d.str("sim").takeIf { it.isNotEmpty() }?.let { put(CallLog.Calls.PHONE_ACCOUNT_ID, it) }
            }
            val uri = context.contentResolver.insert(CallLog.Calls.CONTENT_URI, v) ?: return null
            val id = uri.lastPathSegment ?: return null
            made.add(id)
            return id
        }

        override fun discard(change: ConnectPull.Change, localId: String) {
            if (made.remove(localId)) context.contentResolver.delete(CallLog.Calls.CONTENT_URI, "${CallLog.Calls._ID} = ?", arrayOf(localId))
        }
    }

    // ------------------------------------------------------------------ texts

    /**
     * Texts ("messages", ids "sms<id>"): a text still on the phone is matched by its number, time and words. Texts
     * can only be put back by the default texting app, so this waits until Plenty Talk or Messages is it.
     */
    class Texts(private val context: Context) : ConnectRestore.App {
        override val collections = listOf(TalkSync.MESSAGES)
        private val made = HashSet<String>()

        override fun isHere(change: ConnectPull.Change, localId: String): Boolean {
            val id = localId.removePrefix("sms").toLongOrNull() ?: return true // not a text this app sends: leave it
            return context.contentResolver.query(Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms._ID), "${Telephony.Sms._ID} = ?", arrayOf(id.toString()), null)
                ?.use { it.count > 0 } == true
        }

        override fun restore(change: ConnectPull.Change): String? {
            val d = change.data ?: return null
            val date = (d["date"] as? JsonPrimitive)?.longOrNull ?: return null
            val address = d.strings("addresses").firstOrNull().orEmpty()
            val body = d.str("body")
            if (address.isBlank()) return null
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY),
                "${Telephony.Sms.DATE} = ?", arrayOf(date.toString()), null,
            )?.use { c ->
                while (c.moveToNext()) {
                    if (digits(c.getString(1) ?: "") == digits(address) && (c.getString(2) ?: "") == body) return "sms" + c.getLong(0)
                }
            }
            val sent = d.str("type") == "out"
            val v = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, date)
                put(Telephony.Sms.READ, if ((d["read"] as? JsonPrimitive)?.booleanOrNull == false) 0 else 1)
                put(Telephony.Sms.SEEN, 1)
                put(Telephony.Sms.TYPE, if (sent) Telephony.Sms.MESSAGE_TYPE_SENT else Telephony.Sms.MESSAGE_TYPE_INBOX)
                d.str("sim").toIntOrNull()?.takeIf { it >= 0 }?.let { put(Telephony.Sms.SUBSCRIPTION_ID, it) }
            }
            val uri = context.contentResolver.insert(Telephony.Sms.CONTENT_URI, v) ?: return null
            val id = uri.lastPathSegment?.toLongOrNull() ?: return null
            made.add("sms$id")
            return "sms$id"
        }

        override fun discard(change: ConnectPull.Change, localId: String) {
            if (!made.remove(localId)) return
            val id = localId.removePrefix("sms")
            context.contentResolver.delete(Telephony.Sms.CONTENT_URI, "${Telephony.Sms._ID} = ?", arrayOf(id))
        }
    }
}
