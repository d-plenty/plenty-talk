package org.plentysoftware.talk

import android.content.Context
import android.provider.CallLog
import android.provider.ContactsContract.CommonDataKinds
import android.provider.Telephony
import org.plentysoftware.connect.Connect
import org.plentysoftware.connect.ConnectPush
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.fossify.commons.extensions.getIntValue
import org.fossify.commons.extensions.getLongValue
import org.fossify.commons.extensions.getStringValue
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.PERMISSION_READ_CALL_LOG
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.PERMISSION_READ_SMS
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.contacts.Contact
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Sends Plenty Talk's contacts, call history and texts to Plenty Connect, so the household server has a
 * copy (its web page shows them and can download them). Only what changed is sent. Each kind can be turned
 * off in Plenty Connect settings. Texts are sent as text; picture messages' pictures aren't sent yet.
 */
object TalkSync {
    const val CONTACTS = "contacts"
    const val CALLS = "calls"
    const val MESSAGES = "messages"

    private const val EVERY = 15 * 60 * 1000L
    private const val MAX_CALLS = 5000
    private const val MAX_TEXTS = 20000
    private val running = AtomicBoolean(false)

    /** At start: background sync at the phone's interval, what to sync for "Welcome back", and forgetting on leaving. */
    fun setUp(app: android.app.Application) {
        org.plentysoftware.connect.ConnectSync.register(app) { c, force, done -> maybeSync(c, force, done) }
        org.plentysoftware.connect.Connect.onLeft = { c ->
            org.plentysoftware.connect.FamilyContacts.forget(c, Connect.client(c))
            ContactGroups.forget(c)
        }
        org.plentysoftware.welcome.PlentyWelcome.connectKinds = listOf(CONTACTS to app.getString(org.fossify.phone.R.string.ts_sync_contacts)) +
            (if (org.plentysoftware.talk.Flavour.calls) listOf(CALLS to app.getString(org.fossify.phone.R.string.ts_sync_calls)) else emptyList()) +
            (if (org.plentysoftware.talk.texting.Texting.available) listOf(MESSAGES to app.getString(org.fossify.phone.R.string.ts_sync_texts)) else emptyList())
    }

    /** Syncs in the background if it's been a while (or [force]). [done] gets a problem to show, or null. */
    fun maybeSync(context: Context, force: Boolean = false, done: ((String?) -> Unit)? = null) {
        val app = context.applicationContext
        val client = Connect.client(app)
        if (!client.isJoined) {
            done?.invoke(null)
            return
        }
        if (!force && System.currentTimeMillis() - Connect.lastSync(app) < EVERY) {
            done?.invoke(null)
            return
        }
        if (!running.compareAndSet(false, true)) {
            done?.invoke(null)
            return
        }

        ensureBackgroundThread {
            val problem = try {
                val push = ConnectPush(app, client)
                // your own contacts, calls and texts from an old install or an old phone, back first (Plenty Connect 0.11)
                TalkRestore.run(app, client)
                if (Connect.sends(app, CONTACTS)) {
                    // the household's family contacts, two ways, kept as private contacts in a Family group
                    try {
                        org.plentysoftware.connect.FamilyContacts.sync(app, client)
                    } catch (e: Exception) {
                        if (e is org.plentysoftware.connect.ConnectClient.ConnectException && e.code == "unreachable") throw e
                    }
                    if (app.hasPermission(PERMISSION_READ_CONTACTS)) {
                        // null: the phone's contacts couldn't be read this time, so nothing is sent (or deleted)
                        ownContacts(app, client.deviceId?.take(12)?.plus(".") ?: "")?.let { records ->
                            push.push(CONTACTS, records.first) { records.second[it] ?: "private" }
                            org.plentysoftware.connect.FamilyContacts.sentOwn(app, client, records.first)
                        }
                    }
                }
                if (org.plentysoftware.talk.Flavour.calls && Connect.sends(app, CALLS) && app.hasPermission(PERMISSION_READ_CALL_LOG)) {
                    calls(app)?.let { push.push(CALLS, it.records, it.older) { "private" } }
                }
                if (org.plentysoftware.talk.texting.Texting.available && Connect.sends(app, MESSAGES) && app.hasPermission(PERMISSION_READ_SMS)) {
                    texts(app)?.let { push.push(MESSAGES, it.records, it.older) { "private" } }
                }
                Connect.setLastSync(app, System.currentTimeMillis())
                null
            } catch (e: Exception) {
                e.message ?: e.javaClass.simpleName
            } finally {
                running.set(false)
            }
            Connect.setLastProblem(app, problem)
            done?.invoke(problem)
        }
    }

    // ------------------------------------------------------------------ what's sent

    /**
     * Your own contacts (not the ones shared with you, nor ones in a group kept on this phone only), and the groups
     * you've shared, first. Each contact is shared the way its groups are. Returns the records and each one's share.
     */
    private fun ownContacts(context: Context, prefix: String): Pair<Map<String, JsonObject>, Map<String, String>>? {
        var all: List<Contact> = emptyList()
        val latch = CountDownLatch(1)
        ContactsHelper(context).getContacts(getAll = true, showOnlyContactsWithNumbers = false) {
            all = ArrayList(it)
            latch.countDown()
        }
        // still reading after two minutes: try again next time rather than send a half list
        if (!latch.await(2, TimeUnit.MINUTES)) return null
        val theirs = org.plentysoftware.connect.FamilyContacts.localIds(context)
        val mirrorGroups = org.plentysoftware.connect.FamilyContacts.mirrorGroupIds(context)
        val records = LinkedHashMap<String, JsonObject>()
        val shares = HashMap<String, String>()
        val sharedGroups = ContactGroups.shared(context)
        for (g in sharedGroups) {
            if (ContactGroups.isLocal(context, g)) continue
            records[ContactGroups.idOf(g)] = buildJsonObject { put("kind", "group"); put("name", g) }
            shares[ContactGroups.idOf(g)] = ContactGroups.shareOf(context, g)
        }
        for (c in all) {
            if (c.id in theirs || c.groups.any { (it.id ?: -1L) in mirrorGroups }) continue
            val groups = c.groups.map { it.title }
            if (groups.any { ContactGroups.isLocal(context, it) }) continue
            val id = c.id.toString()
            val inShared = groups.filter { it in sharedGroups }
            records[id] = buildJsonObject {
                contact(c).forEach { (k, v) -> put(k, v) }
                if (inShared.isNotEmpty()) put("groupIds", buildJsonArray { inShared.forEach { add(kotlinx.serialization.json.JsonPrimitive(prefix + ContactGroups.idOf(it))) } })
            }
            shares[id] = ContactGroups.shareFor(context, inShared)
        }
        return records to shares
    }

    private fun contact(c: Contact) = buildJsonObject {
        put("name", buildJsonObject {
            put("given", c.firstName)
            put("family", c.surname)
            put("middle", c.middleName)
            put("prefix", c.prefix)
            put("suffix", c.suffix)
            put("display", c.getNameToDisplay())
        })
        put("phones", buildJsonArray {
            c.phoneNumbers.forEach { p ->
                add(buildJsonObject {
                    put("type", TalkRecords.phoneType(p.type, p.label))
                    put("number", p.value)
                })
            }
        })
        put("emails", buildJsonArray {
            c.emails.forEach { e ->
                add(buildJsonObject {
                    put("type", TalkRecords.kindType(e.type, e.label))
                    put("address", e.value)
                })
            }
        })
        put("addresses", buildJsonArray {
            c.addresses.forEach { a ->
                add(buildJsonObject {
                    put("type", TalkRecords.kindType(a.type, a.label))
                    put("street", a.street.ifEmpty { a.value })
                    put("city", a.city)
                    put("region", a.region)
                    put("postcode", a.postcode)
                    put("country", a.country)
                })
            }
        })
        put("org", listOf(c.organization.company, c.organization.jobPosition).filter { it.isNotEmpty() }.joinToString(", "))
        put("birthday", c.events.firstOrNull { it.type == CommonDataKinds.Event.TYPE_BIRTHDAY }?.value ?: "")
        put("notes", c.notes)
        put("groups", buildJsonArray { c.groups.forEach { add(kotlinx.serialization.json.JsonPrimitive(it.title)) } })
        put("starred", c.starred == 1)
        put("source", c.source)
    }

    /** What's read from the phone: the newest [records], and the ids of the [older] ones past the limit (kept as they are). */
    class Read(val records: Map<String, JsonObject>, val older: Set<String>)

    /** The call history, newest first, or null if the phone wouldn't say (nothing is sent or deleted then). */
    private fun calls(context: Context): Read? {
        val out = LinkedHashMap<String, JsonObject>()
        val older = HashSet<String>()
        val projection = arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.PHONE_ACCOUNT_ID)
        val cursor = context.contentResolver.query(CallLog.Calls.CONTENT_URI, projection, null, null, "${CallLog.Calls.DATE} DESC") ?: return null
        cursor.use {
            while (cursor.moveToNext()) {
                val id = cursor.getLongValue(CallLog.Calls._ID).toString()
                if (out.size >= MAX_CALLS) {
                    older.add(id)
                    continue
                }
                val type = TalkRecords.callType(cursor.getIntValue(CallLog.Calls.TYPE))
                out[id] = buildJsonObject {
                    put("number", cursor.getStringValue(CallLog.Calls.NUMBER) ?: "")
                    put("name", cursor.getStringValue(CallLog.Calls.CACHED_NAME) ?: "")
                    put("type", type)
                    put("start", cursor.getLongValue(CallLog.Calls.DATE))
                    put("duration", cursor.getIntValue(CallLog.Calls.DURATION))
                    put("sim", cursor.getStringValue(CallLog.Calls.PHONE_ACCOUNT_ID) ?: "")
                }
            }
        }
        return Read(out, older)
    }

    /** The texts, newest first, or null if the phone wouldn't say (nothing is sent or deleted then). */
    private fun texts(context: Context): Read? {
        val out = LinkedHashMap<String, JsonObject>()
        val older = HashSet<String>()
        val projection = arrayOf(Telephony.Sms._ID, Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.TYPE, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.READ, Telephony.Sms.SUBSCRIPTION_ID)
        val cursor = context.contentResolver.query(Telephony.Sms.CONTENT_URI, projection, null, null, "${Telephony.Sms.DATE} DESC") ?: return null
        cursor.use {
            while (cursor.moveToNext()) {
                val id = "sms" + cursor.getLongValue(Telephony.Sms._ID)
                if (out.size >= MAX_TEXTS) {
                    older.add(id)
                    continue
                }
                val sent = cursor.getIntValue(Telephony.Sms.TYPE) != Telephony.Sms.MESSAGE_TYPE_INBOX
                out[id] = buildJsonObject {
                    put("thread", cursor.getLongValue(Telephony.Sms.THREAD_ID).toString())
                    put("addresses", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(cursor.getStringValue(Telephony.Sms.ADDRESS) ?: "")) })
                    put("type", if (sent) "out" else "in")
                    put("body", cursor.getStringValue(Telephony.Sms.BODY) ?: "")
                    put("date", cursor.getLongValue(Telephony.Sms.DATE))
                    put("read", cursor.getIntValue(Telephony.Sms.READ) == 1)
                    put("sim", cursor.getIntValue(Telephony.Sms.SUBSCRIPTION_ID).toString())
                    put("parts", buildJsonArray { })
                }
            }
        }
        return Read(out, older)
    }
}
