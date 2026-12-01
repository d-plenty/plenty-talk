package family.plenty.talk.home

import android.content.Context
import android.provider.CallLog.Calls
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.google.gson.Gson
import family.plenty.talk.talkConfig
import family.plenty.talk.texting.HomeText
import family.plenty.talk.texting.Texting
import family.plenty.ui.PlentyPins
import family.plenty.ui.PlentyUi
import org.fossify.commons.extensions.baseConfig
import org.fossify.commons.extensions.getMyContactsCursor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.Converters
import org.fossify.commons.helpers.MyContactsContentProvider
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.PERMISSION_READ_SMS
import org.fossify.commons.helpers.SMT_PRIVATE
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.contacts.Contact
import org.fossify.phone.R
import org.fossify.phone.activities.SimpleActivity
import org.fossify.phone.dialogs.SelectContactDialog
import org.fossify.phone.extensions.config
import org.fossify.phone.extensions.handleGenericContactClick
import org.fossify.phone.extensions.startCallWithConfirmationCheck
import org.fossify.phone.extensions.startContactDetailsIntent
import org.fossify.phone.helpers.RecentsHelper
import org.fossify.phone.models.RecentCall

/**
 * Pinned people: up to [PlentyPins.MAX] (two rows of four). They're Android's starred contacts (the same
 * "favourites" Fossify Phone and Contacts use), so pinning here stars them everywhere, in Fossify Phone's
 * custom favourites order. Shown inside the top bar on Calls, and at the top of Messages and Contacts.
 */
class TalkPins(private val activity: SimpleActivity) {
    var pinned = listOf<Contact>()
        private set
    private var everyone = listOf<Contact>()

    fun load(done: () -> Unit) {
        if (!activity.hasPermission(PERMISSION_READ_CONTACTS)) {
            done()
            return
        }
        val privateCursor = activity.getMyContactsCursor(favoritesOnly = false, withPhoneNumbersOnly = false)
        ContactsHelper(activity).getContacts(showOnlyContactsWithNumbers = false) { contacts ->
            if (SMT_PRIVATE !in activity.baseConfig.ignoredContactSources) {
                contacts.addAll(MyContactsContentProvider.getContacts(activity, privateCursor))
            }
            everyone = contacts
            pinned = sorted(contacts.filter { it.starred == 1 }.distinctBy { it.contactId }).take(PlentyPins.MAX)
            activity.runOnUiThread(done)
        }
    }

    fun asPins(): List<PlentyPins.Pin> = pinned.map { c ->
        PlentyPins.Pin(c.contactId.toString(), c.getNameToDisplay(), null, activity.getString(R.string.talk_pin_description, c.getNameToDisplay()))
    }

    fun contact(pin: PlentyPins.Pin) = pinned.firstOrNull { it.contactId.toString() == pin.key }

    private fun sorted(starred: List<Contact>): List<Contact> {
        val order = activity.config.favoritesContactsOrder
        if (!activity.config.isCustomOrderSelected || order.isEmpty()) return starred
        val positions = Converters().jsonToStringList(order).withIndex().associate { it.value to it.index }
        return starred.sortedBy { positions[it.contactId.toString()] ?: Int.MAX_VALUE }
    }

    /** Tapping a pin: on Calls it calls (or opens, per settings), on Messages it texts, on Contacts it opens. */
    fun tap(contact: Contact, mode: Mode) {
        when (mode) {
            Mode.CALL -> activity.handleGenericContactClick(contact)
            Mode.TEXT -> contact.phoneNumbers.firstOrNull()?.let { Texting.textNumber(activity, it.normalizedNumber.ifEmpty { it.value }) } ?: activity.startContactDetailsIntent(contact)
            Mode.OPEN -> activity.startContactDetailsIntent(contact)
        }
    }

    enum class Mode { CALL, TEXT, OPEN }

    /** Holding a pin: open, move, send once, unpin. */
    fun menu(contact: Contact, anchor: View, changed: () -> Unit) {
        val index = pinned.indexOf(contact)
        val menu = androidx.appcompat.widget.PopupMenu(activity, anchor)
        menu.menu.add(0, 1, 0, R.string.talk_open_contact)
        if (family.plenty.talk.Flavour.calls) menu.menu.add(0, 6, 1, R.string.talk_call)
        if (Texting.available) menu.menu.add(0, 7, 2, R.string.talk_text)
        if (index > 0) menu.menu.add(0, 2, 3, R.string.talk_move_left)
        if (index in 0 until pinned.lastIndex) menu.menu.add(0, 3, 4, R.string.talk_move_right)
        menu.menu.add(0, 5, 5, R.string.talk_send_once)
        menu.menu.add(0, 4, 6, R.string.talk_unpin)
        menu.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> activity.startContactDetailsIntent(contact)
                6 -> activity.startCallWithConfirmationCheck(contact)
                7 -> tap(contact, Mode.TEXT)
                5 -> family.plenty.share.SendOnce(activity, contact.getNameToDisplay(), vCard(contact))
                2 -> move(index, index - 1, changed)
                3 -> move(index, index + 1, changed)
                4 -> {
                    ContactsHelper(activity).removeFavorites(arrayListOf(contact))
                    pinned = pinned - contact
                    anchor.postDelayed({ load(changed) }, SAVE_DELAY)
                }
            }
            true
        }
        menu.show()
    }

    private fun move(from: Int, to: Int, changed: () -> Unit) {
        val list = pinned.toMutableList()
        list.add(to, list.removeAt(from))
        pinned = list
        activity.config.favoritesContactsOrder = Gson().toJson(list.map { it.contactId })
        activity.config.isCustomOrderSelected = true
        changed()
    }

    /** Pin someone else (while there's room). */
    fun add(anchor: View, changed: () -> Unit) {
        if (pinned.size >= PlentyPins.MAX) {
            activity.toast(R.string.talk_pins_full)
            return
        }
        val choices = everyone.filter { it.starred != 1 }.distinctBy { it.contactId }.sorted()
        SelectContactDialog(activity, choices) { contact ->
            ContactsHelper(activity).addFavorites(arrayListOf(contact))
            if (activity.config.isCustomOrderSelected) {
                activity.config.favoritesContactsOrder = Gson().toJson((pinned + contact).map { it.contactId })
            }
            anchor.postDelayed({ load(changed) }, SAVE_DELAY)
        }
    }

    companion object {
        // starring is saved in the background; give it a moment before reading it back
        private const val SAVE_DELAY = 400L

        /** A small vCard (name, numbers, emails) that fits in a QR code. */
        fun vCard(contact: Contact) = buildString {
            fun esc(v: String) = v.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
            append("BEGIN:VCARD\nVERSION:3.0\n")
            append("N:${esc(contact.surname)};${esc(contact.firstName)};${esc(contact.middleName)};${esc(contact.prefix)};${esc(contact.suffix)}\n")
            append("FN:${esc(contact.getNameToDisplay())}\n")
            contact.phoneNumbers.forEach { append("TEL:${it.value}\n") }
            contact.emails.forEach { append("EMAIL:${it.value}\n") }
            if (contact.organization.company.isNotEmpty()) append("ORG:${esc(contact.organization.company)}\n")
            append("END:VCARD")
        }
    }
}

/** One thing that needs you: a missed call you haven't returned, or a text you haven't read. */
sealed class NeedsYouItem(val title: String, val detail: String, val time: String, val at: Long) {
    class Call(val call: RecentCall, title: String, detail: String, time: String, at: Long) : NeedsYouItem(title, detail, time, at)
    class Text(val text: HomeText, title: String, detail: String, time: String, at: Long) : NeedsYouItem(title, detail, time, at)
}

object NeedsYou {
    private const val WINDOW = 2 * 24 * 60 * 60 * 1000L
    const val MAX = 3

    /** Missed calls in the last two days (only the latest call with each number, if not returned since) and unread texts, newest first. */
    fun build(context: Context, calls: List<RecentCall>, texts: List<HomeText>, now: Long = System.currentTimeMillis()): List<NeedsYouItem> {
        val out = ArrayList<NeedsYouItem>()
        val seen = HashSet<String>()
        calls.sortedByDescending { it.startTS }.forEach { call ->
            if (call.isUnknownNumber || !seen.add(call.phoneNumber)) return@forEach
            if (call.type == Calls.MISSED_TYPE && now - call.startTS < WINDOW) {
                val count = call.groupedCalls?.count { it.type == Calls.MISSED_TYPE } ?: 1
                val detail = if (count > 1) context.getString(R.string.talk_missed_calls, count) else context.getString(R.string.talk_missed_call)
                out.add(NeedsYouItem.Call(call, call.name, detail, time(context, call.startTS), call.startTS))
            }
        }
        texts.filter { !it.read }.forEach { out.add(NeedsYouItem.Text(it, it.title, it.snippet, time(context, it.dateMs), it.dateMs)) }
        return out.sortedByDescending { it.at }
    }

    fun time(context: Context, ts: Long): String =
        if (android.text.format.DateUtils.isToday(ts)) android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(ts))
        else android.text.format.DateUtils.getRelativeTimeSpanString(ts, System.currentTimeMillis(), android.text.format.DateUtils.DAY_IN_MILLIS).toString()
}

/**
 * "Needs you", at the top of Calls: up to three missed calls and unread texts, each with Call back or
 * Reply. Hidden when there's nothing (or when turned off in Calls settings).
 */
class NeedsYouView(private val activity: SimpleActivity) : LinearLayout(activity) {
    init {
        orientation = VERTICAL
        visibility = GONE
        setPadding(PlentyUi.dp(context, 12), PlentyUi.dp(context, 8), PlentyUi.dp(context, 12), 0)
    }

    fun refresh() {
        if (!activity.talkConfig.showNeedsYou || !family.plenty.talk.Flavour.calls) {
            visibility = GONE
            return
        }
        RecentsHelper(activity).getRecentCalls(queryLimit = 200) { calls ->
            ensureBackgroundThread {
                val texts = if (Texting.available && activity.hasPermission(PERMISSION_READ_SMS)) Texting.conversations(activity) else emptyList()
                val items = NeedsYou.build(activity, calls, texts)
                activity.runOnUiThread { show(items) }
            }
        }
    }

    private fun show(items: List<NeedsYouItem>) {
        removeAllViews()
        if (items.isEmpty()) {
            visibility = GONE
            return
        }
        visibility = VISIBLE
        addView(PlentyUi.text(context, context.getString(R.string.talk_needs_you).uppercase(), 0.72f, bold = true).apply {
            alpha = 0.75f
            letterSpacing = 0.06f
            setPadding(PlentyUi.dp(context, 6), 0, 0, PlentyUi.dp(context, 6))
            contentDescription = context.getString(R.string.talk_needs_you)
            androidx.core.view.ViewCompat.setAccessibilityHeading(this, true)
        })
        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            PlentyUi.card(this)
            clipToOutline = true
        }
        items.take(NeedsYou.MAX).forEachIndexed { i, item ->
            if (i > 0) card.addView(View(context).apply { setBackgroundColor(context.getProperTextColor()); alpha = 0.08f }, LayoutParams(LayoutParams.MATCH_PARENT, PlentyUi.dp(context, 1)))
            card.addView(row(item))
        }
        addView(card)
    }

    private fun row(item: NeedsYouItem): View {
        val accent = context.getProperPrimaryColor()
        val line = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = PlentyUi.dp(context, 64)
            setPadding(PlentyUi.dp(context, 12), PlentyUi.dp(context, 8), PlentyUi.dp(context, 8), PlentyUi.dp(context, 8))
        }
        line.addView(PlentyUi.avatar(context, item.title, null, 40))
        val texts = LinearLayout(context).apply { orientation = VERTICAL; setPadding(PlentyUi.dp(context, 12), 0, PlentyUi.dp(context, 8), 0) }
        texts.addView(PlentyUi.text(context, item.title, 1f, bold = true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        texts.addView(PlentyUi.text(context, "${item.detail} · ${item.time}", 0.82f, color = if (item is NeedsYouItem.Call) 0xFFE5484D.toInt().let { family.plenty.theme.PlentyTheme.readableAccent(it, family.plenty.ui.PlentyUi.cardColor(context), false) } else context.getProperTextColor()).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            if (item !is NeedsYouItem.Call) alpha = 0.75f
        })
        line.addView(texts, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val label = context.getString(if (item is NeedsYouItem.Call) R.string.talk_call_back else R.string.talk_reply)
        val button = PlentyUi.text(context, label, 0.85f, color = family.plenty.theme.PlentyTheme.onColor(accent), bold = true).apply {
            gravity = Gravity.CENTER
            minHeight = PlentyUi.dp(context, 40)
            setPadding(PlentyUi.dp(context, 16), 0, PlentyUi.dp(context, 16), 0)
            background = PlentyUi.rounded(context, accent, 20)
            contentDescription = "$label, ${item.title}"
            setOnClickListener { act(item) }
        }
        line.addView(button)
        line.isFocusable = true
        line.contentDescription = "${item.title}, ${item.detail}, ${item.time}"
        line.setOnClickListener { act(item) }
        return line
    }

    private fun act(item: NeedsYouItem) {
        when (item) {
            is NeedsYouItem.Call -> activity.startCallWithConfirmationCheck(item.call.phoneNumber, item.call.name)
            is NeedsYouItem.Text -> Texting.openThread(activity, item.text.threadId, item.text.title)
        }
    }
}
