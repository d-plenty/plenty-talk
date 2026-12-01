package family.plenty.talk.home

import android.content.Context
import android.content.Intent
import android.provider.CallLog.Calls
import android.util.AttributeSet
import android.widget.RelativeLayout
import org.fossify.commons.extensions.baseConfig
import org.fossify.commons.extensions.getMyContactsCursor
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.MyContactsContentProvider
import org.fossify.commons.helpers.PERMISSION_READ_SMS
import org.fossify.commons.helpers.SMT_PRIVATE
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.contacts.Contact
import family.plenty.talk.talkConfig
import org.fossify.messages.activities.ThreadActivity
import org.fossify.messages.extensions.conversationsDB
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.THREAD_TITLE
import org.fossify.messages.models.Conversation
import org.fossify.phone.R
import org.fossify.phone.activities.SimpleActivity
import org.fossify.phone.databinding.TalkFragmentHomeBinding
import org.fossify.phone.dialogs.SelectContactDialog
import org.fossify.phone.extensions.config
import org.fossify.phone.extensions.handleGenericContactClick
import org.fossify.phone.extensions.startCallWithConfirmationCheck
import org.fossify.phone.extensions.startContactDetailsIntent
import org.fossify.phone.helpers.RecentsHelper
import org.fossify.phone.models.RecentCall
import com.google.gson.Gson
import org.fossify.commons.helpers.Converters

/**
 * Plenty Talk's Home tab: what needs you (missed calls you haven't returned, unread texts), the people
 * you've pinned (up to [MAX_PINS]) and your most recent calls and texts in one list.
 *
 * Pinned people are Android's starred contacts (the same "favourites" Fossify Phone and Contacts use), so
 * pinning here stars them everywhere, and their order is Fossify Phone's custom favourites order.
 */
class HomeView(context: Context, attributeSet: AttributeSet) : RelativeLayout(context, attributeSet) {
    private lateinit var binding: TalkFragmentHomeBinding
    private var activity: SimpleActivity? = null
    private var adapter: HomeAdapter? = null
    private var pinned = listOf<Contact>()
    private var allContacts = listOf<Contact>()

    override fun onFinishInflate() {
        super.onFinishInflate()
        binding = TalkFragmentHomeBinding.bind(this)
    }

    fun setupView(activity: SimpleActivity) {
        this.activity = activity
        adapter = HomeAdapter(activity, ::onItemClick, ::onItemButtonClick, ::onPinClick, ::onPinLongClick, ::onAddPinClick)
        binding.homeList.adapter = adapter
    }

    fun setupColors() {
        adapter?.updateColors()
    }

    /** Loads calls, texts and pinned people, then shows them. Everything is read in the background. */
    fun refresh() {
        val activity = activity ?: return
        val privateCursor = activity.getMyContactsCursor(favoritesOnly = false, withPhoneNumbersOnly = true)
        ContactsHelper(activity).getContacts(showOnlyContactsWithNumbers = true) { contacts ->
            if (SMT_PRIVATE !in activity.baseConfig.ignoredContactSources) {
                contacts.addAll(MyContactsContentProvider.getContacts(activity, privateCursor))
            }
            allContacts = contacts
            pinned = sortPins(contacts.filter { it.starred == 1 }).take(MAX_PINS)

            RecentsHelper(activity).getRecentCalls(queryLimit = CALLS_TO_READ) { calls ->
                ensureBackgroundThread {
                    val conversations = if (activity.hasPermission(PERMISSION_READ_SMS)) {
                        try {
                            activity.conversationsDB.getNonArchived()
                        } catch (_: Exception) {
                            emptyList()
                        }
                    } else {
                        emptyList()
                    }

                    val talk = activity.talkConfig
                    val items = HomeItems.build(activity, calls, conversations, pinned, MAX_PINS, talk.recentCount, talk.showNeedsYou)
                    activity.runOnUiThread {
                        adapter?.submit(items)
                    }
                }
            }
        }
    }

    private fun sortPins(starred: List<Contact>): List<Contact> {
        val activity = activity ?: return starred
        val order = activity.config.favoritesContactsOrder
        if (!activity.config.isCustomOrderSelected || order.isEmpty()) {
            return starred
        }

        val positions = Converters().jsonToStringList(order).withIndex().associate { it.value to it.index }
        return starred.sortedBy { positions[it.contactId.toString()] ?: Int.MAX_VALUE }
    }

    // ------------------------------------------------------------------ clicks

    private fun onItemClick(item: HomeItem) {
        val activity = activity ?: return
        when (item) {
            is HomeItem.Call -> activity.startCallWithConfirmationCheck(item.call.phoneNumber, item.call.name)
            is HomeItem.Text -> openThread(item.conversation)
            else -> {}
        }
    }

    private fun onItemButtonClick(item: HomeItem) = onItemClick(item)

    private fun openThread(conversation: Conversation) {
        val activity = activity ?: return
        Intent(activity, ThreadActivity::class.java).apply {
            putExtra(THREAD_ID, conversation.threadId)
            putExtra(THREAD_TITLE, conversation.title)
            activity.startActivity(this)
        }
    }

    private fun onPinClick(contact: Contact) {
        activity?.handleGenericContactClick(contact)
    }

    private fun onPinLongClick(contact: Contact, anchor: android.view.View) {
        val activity = activity ?: return
        val index = pinned.indexOf(contact)
        val menu = androidx.appcompat.widget.PopupMenu(activity, anchor)
        menu.menu.add(0, 1, 0, R.string.talk_open_contact)
        if (index > 0) menu.menu.add(0, 2, 1, R.string.talk_move_left)
        if (index in 0 until pinned.lastIndex) menu.menu.add(0, 3, 2, R.string.talk_move_right)
        menu.menu.add(0, 5, 3, R.string.talk_send_once)
        menu.menu.add(0, 4, 4, R.string.talk_unpin)
        menu.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> activity.startContactDetailsIntent(contact)
                5 -> family.plenty.share.SendOnce(activity, contact.getNameToDisplay(), vCard(contact))
                2 -> movePin(index, index - 1)
                3 -> movePin(index, index + 1)
                4 -> {
                    ContactsHelper(activity).removeFavorites(arrayListOf(contact))
                    pinned = pinned - contact
                    postDelayed({ refresh() }, PIN_SAVE_DELAY)
                }
            }
            true
        }
        menu.show()
    }

    /** A small vCard (name, numbers, emails) that fits in a QR code. */
    private fun vCard(contact: Contact) = buildString {
        fun esc(v: String) = v.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
        append("BEGIN:VCARD\nVERSION:3.0\n")
        append("N:${esc(contact.surname)};${esc(contact.firstName)};${esc(contact.middleName)};${esc(contact.prefix)};${esc(contact.suffix)}\n")
        append("FN:${esc(contact.getNameToDisplay())}\n")
        contact.phoneNumbers.forEach { append("TEL:${it.value}\n") }
        contact.emails.forEach { append("EMAIL:${it.value}\n") }
        if (contact.organization.company.isNotEmpty()) append("ORG:${esc(contact.organization.company)}\n")
        append("END:VCARD")
    }

    private fun movePin(from: Int, to: Int) {
        val activity = activity ?: return
        val list = pinned.toMutableList()
        list.add(to, list.removeAt(from))
        pinned = list
        activity.config.favoritesContactsOrder = Gson().toJson(list.map { it.contactId })
        activity.config.isCustomOrderSelected = true
        refresh()
    }

    private fun onAddPinClick() {
        val activity = activity ?: return
        if (pinned.size >= MAX_PINS) {
            activity.toast(R.string.talk_pins_full)
            return
        }

        val choices = allContacts.filter { it.starred != 1 }.distinctBy { it.contactId }.sorted()
        SelectContactDialog(activity, choices) { contact ->
            ContactsHelper(activity).addFavorites(arrayListOf(contact))
            if (activity.config.isCustomOrderSelected) {
                activity.config.favoritesContactsOrder = Gson().toJson((pinned + contact).map { it.contactId })
            }
            postDelayed({ refresh() }, PIN_SAVE_DELAY)
        }
    }

    companion object {
        const val MAX_PINS = 10
        private const val CALLS_TO_READ = 300
        // starring is saved in the background; give it a moment before reading it back
        private const val PIN_SAVE_DELAY = 400L
    }
}

/** What Home shows, in order. */
sealed class HomeItem {
    data class Greeting(val date: String, val greeting: String) : HomeItem()
    data class Label(val text: String, val action: String? = null) : HomeItem()
    data class Pins(val contacts: List<Contact>, val canAdd: Boolean) : HomeItem()
    data class Call(val call: RecentCall, val title: String, val detail: String, val time: String, val needsYou: Boolean) : HomeItem()
    data class Text(val conversation: Conversation, val title: String, val detail: String, val time: String, val needsYou: Boolean) : HomeItem()
    data class Empty(val text: String) : HomeItem()
}

object HomeItems {
    private const val NEEDS_YOU_WINDOW = 2 * 24 * 60 * 60 * 1000L
    private const val MAX_NEEDS_YOU = 4

    fun build(
        context: Context,
        calls: List<RecentCall>,
        conversations: List<Conversation>,
        pinned: List<Contact>,
        maxPins: Int,
        recentShown: Int,
        showNeedsYou: Boolean,
    ): List<HomeItem> {
        val now = System.currentTimeMillis()
        val items = ArrayList<HomeItem>()
        items.add(greeting(context, now))

        // Needs you: missed calls not returned since, and unread texts
        val needs = ArrayList<Pair<Long, HomeItem>>()
        val seenNumbers = HashSet<String>()
        calls.sortedByDescending { it.startTS }.forEach { call ->
            val number = call.phoneNumber
            if (call.isUnknownNumber || !seenNumbers.add(number)) {
                return@forEach // only the latest call with each number counts
            }

            if (call.type == Calls.MISSED_TYPE && now - call.startTS < NEEDS_YOU_WINDOW) {
                val count = call.groupedCalls?.count { it.type == Calls.MISSED_TYPE } ?: 1
                val detail = if (count > 1) context.getString(R.string.talk_missed_calls, count) else context.getString(R.string.talk_missed_call)
                needs.add(call.startTS to HomeItem.Call(call, call.name, detail, time(context, call.startTS), needsYou = true))
            }
        }

        conversations.filter { !it.read }.forEach {
            val ts = it.date * 1000L
            needs.add(ts to HomeItem.Text(it, it.title, it.snippet, time(context, ts), needsYou = true))
        }

        val needsShown = if (showNeedsYou) needs.sortedByDescending { it.first }.take(MAX_NEEDS_YOU).map { it.second } else emptyList()
        if (needsShown.isNotEmpty()) {
            items.add(HomeItem.Label(context.getString(R.string.talk_needs_you)))
            items.addAll(needsShown)
        }

        // Pinned
        items.add(HomeItem.Label(context.getString(R.string.talk_pinned_count, pinned.size, maxPins)))
        items.add(HomeItem.Pins(pinned, pinned.size < maxPins))

        // Recent: calls and texts together, newest first, leaving out what's already under Needs you
        val shownCalls = needsShown.filterIsInstance<HomeItem.Call>().map { it.call.id }.toSet()
        val shownThreads = needsShown.filterIsInstance<HomeItem.Text>().map { it.conversation.threadId }.toSet()
        val recent = ArrayList<Pair<Long, HomeItem>>()
        calls.filter { it.id !in shownCalls }.forEach { call ->
            val kind = when (call.type) {
                Calls.MISSED_TYPE -> R.string.talk_missed_call
                Calls.OUTGOING_TYPE -> R.string.talk_outgoing_call
                else -> R.string.talk_incoming_call
            }
            recent.add(call.startTS to HomeItem.Call(call, call.name, context.getString(kind), time(context, call.startTS), needsYou = false))
        }
        conversations.filter { it.threadId !in shownThreads }.forEach {
            val ts = it.date * 1000L
            recent.add(ts to HomeItem.Text(it, it.title, it.snippet, time(context, ts), needsYou = false))
        }

        items.add(HomeItem.Label(context.getString(R.string.talk_recent)))
        val recentShownItems = recent.sortedByDescending { it.first }.take(recentShown).map { it.second }
        if (recentShownItems.isEmpty()) {
            items.add(HomeItem.Empty(context.getString(R.string.talk_nothing_yet)))
        } else {
            items.addAll(recentShownItems)
        }
        return items
    }

    private fun greeting(context: Context, now: Long): HomeItem.Greeting {
        val hour = java.util.Calendar.getInstance().apply { timeInMillis = now }.get(java.util.Calendar.HOUR_OF_DAY)
        val greeting = when {
            hour < 12 -> R.string.talk_good_morning
            hour < 18 -> R.string.talk_good_afternoon
            else -> R.string.talk_good_evening
        }
        val date = android.text.format.DateFormat.format("EEEE d MMMM", now).toString()
        return HomeItem.Greeting(date, context.getString(greeting))
    }

    private fun time(context: Context, ts: Long): String {
        val today = android.text.format.DateUtils.isToday(ts)
        return if (today) {
            android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(ts))
        } else {
            android.text.format.DateUtils.getRelativeTimeSpanString(ts, System.currentTimeMillis(), android.text.format.DateUtils.DAY_IN_MILLIS).toString()
        }
    }
}
