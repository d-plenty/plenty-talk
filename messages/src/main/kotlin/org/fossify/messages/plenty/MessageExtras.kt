package org.fossify.messages.plenty

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.R
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.deleteMessage
import org.fossify.messages.extensions.moveMessageToRecycleBin
import org.json.JSONArray
import org.json.JSONObject
import org.plentysoftware.ui.PlentyChoice
import org.plentysoftware.ui.PlentyDialogs
import org.plentysoftware.ui.choose

/**
 * Plenty Talk's extras for texting (6 Dec 2026): muting a conversation for a while, quick replies, one-time codes
 * (a copy button, and an optional tidy-up a day later), and a sound for a person or a whole contact group.
 * Kept in their own small settings file, so they go with Export everything and the settings file like any other.
 */
object MessageExtras {
    private const val PREFS = "plenty_message_extras"
    private const val MUTED = "muted"
    private const val REPLIES = "quick_replies"
    private const val COPY_CODES = "copy_codes"
    private const val DELETE_CODES = "delete_codes"
    private const val PENDING_DELETES = "pending_code_deletes"
    private const val SOUNDS = "sounds"
    private const val MMS_CARRIER_MAX = "mms_carrier_max"

    /** Muted until you turn it back on. */
    const val FOREVER = Long.MAX_VALUE

    /** How long a one-time code is kept before it's tidied away, when that's on. */
    const val CODE_KEEP_MS = 24L * 60 * 60 * 1000

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ------------------------------------------------------------------ muting

    private fun muted(context: Context): JSONObject = try {
        JSONObject(prefs(context).getString(MUTED, "{}") ?: "{}")
    } catch (_: Exception) {
        JSONObject()
    }

    /** When [threadId]'s mute ends (ms), [FOREVER], or 0 if it isn't muted. */
    fun mutedUntil(context: Context, threadId: Long): Long {
        val until = muted(context).optLong(threadId.toString(), 0L)
        return if (until > System.currentTimeMillis()) until else 0L
    }

    fun isMuted(context: Context, threadId: Long) = mutedUntil(context, threadId) > 0L

    fun setMuted(context: Context, threadId: Long, until: Long) {
        val all = muted(context)
        // old mutes that have run out are dropped as we go
        val now = System.currentTimeMillis()
        all.keys().asSequence().toList().forEach { if (all.optLong(it) <= now) all.remove(it) }
        if (until > now) all.put(threadId.toString(), until) else all.remove(threadId.toString())
        prefs(context).edit().putString(MUTED, all.toString()).apply()
    }

    /** Every muted conversation and when it ends. */
    fun mutedThreads(context: Context): Map<Long, Long> {
        val all = muted(context)
        val now = System.currentTimeMillis()
        return all.keys().asSequence().mapNotNull { k -> k.toLongOrNull()?.let { it to all.optLong(k) } }.filter { it.second > now }.toMap()
    }

    /** The thread menu's words: "Mute" or "Unmute (until 3:40 pm)". */
    fun muteTitle(context: Context, threadId: Long): String {
        val until = mutedUntil(context, threadId)
        return when {
            until == 0L -> context.getString(R.string.plenty_mute)
            until == FOREVER -> context.getString(R.string.plenty_unmute)
            else -> context.getString(R.string.plenty_unmute_until, whenText(context, until))
        }
    }

    fun whenText(context: Context, at: Long): String {
        val time = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at))
        val sameDay = android.text.format.DateUtils.isToday(at)
        return if (sameDay) time else android.text.format.DateFormat.getMediumDateFormat(context).format(java.util.Date(at)) + " " + time
    }

    /** Mute for 1, 2, 6, 12 or 24 hours or until turned back on; or unmute, if it's muted. */
    fun askMute(activity: Activity, threadId: Long, done: () -> Unit) {
        if (isMuted(activity, threadId)) {
            setMuted(activity, threadId, 0L)
            activity.toast(R.string.plenty_unmuted)
            done()
            return
        }
        val hours = listOf(1, 2, 6, 12, 24)
        val choices = hours.map { h ->
            PlentyChoice(activity.resources.getQuantityString(R.plurals.plenty_mute_hours, h, h)) {
                setMuted(activity, threadId, System.currentTimeMillis() + h * 60L * 60 * 1000)
                activity.toast(R.string.plenty_muted)
                done()
            }
        } + PlentyChoice(activity.getString(R.string.plenty_mute_forever), activity.getString(R.string.plenty_mute_forever_info)) {
            setMuted(activity, threadId, FOREVER)
            activity.toast(R.string.plenty_muted)
            done()
        }
        PlentyDialogs.choose(activity, activity.getString(R.string.plenty_mute), activity.getString(R.string.plenty_mute_explain), choices)
    }

    // ------------------------------------------------------------------ quick replies

    fun quickReplies(context: Context): List<String> {
        val saved = prefs(context).getString(REPLIES, null)
            ?: return context.resources.getStringArray(R.array.plenty_default_quick_replies).toList()
        return try {
            JSONArray(saved).let { a -> (0 until a.length()).map { a.getString(it) }.filter { it.isNotBlank() } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun setQuickReplies(context: Context, replies: List<String>) {
        prefs(context).edit().putString(REPLIES, JSONArray(replies.map { it.trim() }.filter { it.isNotEmpty() }.distinct()).toString()).apply()
    }

    /** Picks one of your quick replies to put in the message box. */
    fun pickQuickReply(activity: Activity, then: (String) -> Unit) {
        val replies = quickReplies(activity)
        if (replies.isEmpty()) {
            activity.toast(R.string.plenty_no_quick_replies)
            return
        }
        PlentyDialogs.choose(activity, activity.getString(R.string.plenty_quick_reply), activity.getString(R.string.plenty_quick_reply_pick), replies.map { r ->
            PlentyChoice(r) { then(r) }
        })
    }

    // ------------------------------------------------------------------ one-time codes

    fun copyCodes(context: Context) = prefs(context).getBoolean(COPY_CODES, true)
    fun setCopyCodes(context: Context, on: Boolean) = prefs(context).edit().putBoolean(COPY_CODES, on).apply()
    fun deleteCodes(context: Context) = prefs(context).getBoolean(DELETE_CODES, false)
    fun setDeleteCodes(context: Context, on: Boolean) = prefs(context).edit().putBoolean(DELETE_CODES, on).apply()

    private val CODE_WORDS = Regex(
        "(?i)\\b(code|otp|one[- ]time|passcode|pass code|pin|verification|verify|security|login|log in|sign[- ]in|2fa|two[- ]factor|authenticat\\w*|confirm\\w*)\\b"
    )
    // 4 to 8 digits (also "123-456" or "123 456"), or a 6 to 8 character mix of capitals and digits with a digit in it
    private val DIGITS = Regex("(?<![\\d\\-/.:,$£€])(\\d{3}[- ]\\d{3}|\\d{4,8})(?![\\d\\-/.:,%])")
    private val MIXED = Regex("\\b(?=[A-Z0-9]{6,8}\\b)(?=[A-Z0-9]*\\d)(?=[A-Z0-9]*[A-Z])[A-Z0-9]{6,8}\\b")

    /**
     * The one-time code in a text, or null. Only texts that talk about a code count (so a phone number, an amount
     * or a date in an ordinary text isn't taken for one); a code written next to the word "code" wins.
     */
    fun codeIn(body: String?): String? {
        if (body.isNullOrBlank() || body.length > 600 || !CODE_WORDS.containsMatchIn(body)) return null
        // years and phone-number-looking runs aren't codes
        val digits = DIGITS.findAll(body).map { it.groupValues[1] }.filter { c ->
            val plain = c.filter { it.isDigit() }
            !(plain.length == 4 && plain.toInt() in 1900..2100)
        }.toList()
        val pick = digits.firstOrNull() ?: MIXED.find(body)?.value ?: return null
        return pick.filter { it.isLetterOrDigit() }
    }

    fun copyCode(context: Context, code: String) {
        val clip = ClipData.newPlainText(context.getString(R.string.plenty_code), code)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            // Android 13 and later: kept out of the clipboard preview, like a password
            clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        }
        try {
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
            // Android 13 and later show their own "Copied" note
            if (android.os.Build.VERSION.SDK_INT < 33) context.toast(context.getString(R.string.plenty_code_copied, code))
        } catch (_: Exception) {
        }
    }

    /** A code just arrived: if tidying codes is on, it goes in a day ([sweep] does it, an alarm wakes it). */
    fun codeArrived(context: Context, messageId: Long, body: String) {
        if (!deleteCodes(context) || codeIn(body) == null) return
        val list = pending(context)
        list.put(JSONObject().put("id", messageId).put("at", System.currentTimeMillis() + CODE_KEEP_MS))
        prefs(context).edit().putString(PENDING_DELETES, list.toString()).apply()
        schedule(context)
    }

    private fun pending(context: Context): JSONArray = try {
        JSONArray(prefs(context).getString(PENDING_DELETES, "[]") ?: "[]")
    } catch (_: Exception) {
        JSONArray()
    }

    /** Tidies away codes whose day is up (to the recycle bin if it's on, so they can still come back). */
    fun sweep(context: Context) {
        val list = pending(context)
        if (list.length() == 0) return
        val now = System.currentTimeMillis()
        val keep = JSONArray()
        val due = ArrayList<Long>()
        for (i in 0 until list.length()) {
            val o = list.optJSONObject(i) ?: continue
            if (o.optLong("at") <= now) due.add(o.optLong("id")) else keep.put(o)
        }
        prefs(context).edit().putString(PENDING_DELETES, keep.toString()).apply()
        if (due.isNotEmpty()) ensureBackgroundThread {
            due.forEach { id ->
                if (context.config.useRecycleBin) context.moveMessageToRecycleBin(id) else context.deleteMessage(id, false)
            }
            org.fossify.messages.helpers.refreshConversations()
            org.fossify.messages.helpers.refreshMessages()
        }
        if (keep.length() > 0) schedule(context)
    }

    private fun schedule(context: Context) {
        val list = pending(context)
        val next = (0 until list.length()).mapNotNull { list.optJSONObject(it)?.optLong("at") }.minOrNull() ?: return
        val pi = PendingIntent.getBroadcast(context, 7311, Intent(context, CodeSweepReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try {
            // not exact: within the hour is fine for tidying up
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).set(AlarmManager.RTC, next, pi)
        } catch (_: Exception) {
        }
    }

    // ------------------------------------------------------------------ sounds for people and groups

    /** A sound for one person ([key] "p:" + their number) or a contact group ([key] "g:" + its name). */
    class Sound(val key: String, val label: String, val uri: String?)

    fun sounds(context: Context): List<Sound> {
        val o = try {
            JSONObject(prefs(context).getString(SOUNDS, "{}") ?: "{}")
        } catch (_: Exception) {
            JSONObject()
        }
        return o.keys().asSequence().mapNotNull { k ->
            o.optJSONObject(k)?.let { Sound(k, it.optString("label", k.drop(2)), it.optString("uri").ifEmpty { null }) }
        }.sortedWith(compareBy({ !it.key.startsWith("g:") }, { it.label.lowercase() })).toList()
    }

    /** Sets (or with [uri] "" makes silent, or with null removes) the sound for [key]. */
    fun setSound(context: Context, key: String, label: String, uri: String?, remove: Boolean = false) {
        val o = try {
            JSONObject(prefs(context).getString(SOUNDS, "{}") ?: "{}")
        } catch (_: Exception) {
            JSONObject()
        }
        if (remove) o.remove(key) else o.put(key, JSONObject().put("label", label).put("uri", uri ?: ""))
        prefs(context).edit().putString(SOUNDS, o.toString()).apply()
    }

    fun personKey(number: String) = "p:" + number.filter { it.isDigit() || it == '+' }.takeLast(9)
    fun groupKey(name: String) = "g:" + name.trim()

    /**
     * The sound for a text from [address]: the person's own, else the first of their contact groups that has one,
     * else null (the normal sound). Read away from the main thread.
     */
    fun soundFor(context: Context, address: String): Sound? {
        val all = sounds(context)
        if (all.isEmpty()) return null
        all.firstOrNull { it.key == personKey(address) }?.let { return it }
        val groups = all.filter { it.key.startsWith("g:") }
        if (groups.isEmpty()) return null
        val names = groupsOf(context, address)
        return groups.firstOrNull { it.key.removePrefix("g:") in names }
    }

    /** The names of the contact groups the person with this number is in. */
    fun groupsOf(context: Context, address: String): Set<String> {
        val names = HashSet<String>()
        try {
            val contactIds = ArrayList<Long>()
            context.contentResolver.query(
                Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address)),
                arrayOf(ContactsContract.PhoneLookup._ID), null, null, null
            )?.use { c -> while (c.moveToNext()) contactIds.add(c.getLong(0)) }
            if (contactIds.isEmpty()) return names
            val groupIds = HashSet<Long>()
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID),
                "${ContactsContract.Data.MIMETYPE} = ? AND ${ContactsContract.Data.CONTACT_ID} IN (${contactIds.joinToString(",")})",
                arrayOf(ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE), null
            )?.use { c -> while (c.moveToNext()) groupIds.add(c.getLong(0)) }
            if (groupIds.isEmpty()) return names
            context.contentResolver.query(
                ContactsContract.Groups.CONTENT_URI, arrayOf(ContactsContract.Groups.TITLE),
                "${ContactsContract.Groups._ID} IN (${groupIds.joinToString(",")})", null, null
            )?.use { c -> while (c.moveToNext()) c.getString(0)?.let { names.add(it.trim()) } }
        } catch (_: Exception) {
            // no contacts permission: no group sounds
        }
        return names
    }

    // ------------------------------------------------------------------ picture messages

    /** Picture messages as big as the carrier allows (on by default): the closest SMS gets to full-quality photos. */
    fun carrierMax(context: Context) = prefs(context).getBoolean(MMS_CARRIER_MAX, true)
    fun setCarrierMax(context: Context, on: Boolean) = prefs(context).edit().putBoolean(MMS_CARRIER_MAX, on).apply()

    /** The largest picture message this phone's carrier takes, in bytes (or null if it doesn't say). */
    fun carrierMaxBytes(context: Context): Long? = try {
        val sm = if (android.os.Build.VERSION.SDK_INT >= 31) context.getSystemService(android.telephony.SmsManager::class.java) else @Suppress("DEPRECATION") android.telephony.SmsManager.getDefault()
        sm?.carrierConfigValues?.getInt(android.telephony.SmsManager.MMS_CONFIG_MAX_MESSAGE_SIZE)?.takeIf { it > 0 }?.toLong()
    } catch (_: Exception) {
        null
    }
}

/** Copies a one-time code from its notification. */
class CopyCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = intent.getStringExtra(EXTRA_CODE)?.takeIf { it.length in 3..12 && it.all { c -> c.isLetterOrDigit() } } ?: return
        MessageExtras.copyCode(context, code)
    }

    companion object {
        const val EXTRA_CODE = "plenty_code"
    }
}

/** Wakes up to tidy away one-time codes whose day is up. */
class CodeSweepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = MessageExtras.sweep(context)
}
