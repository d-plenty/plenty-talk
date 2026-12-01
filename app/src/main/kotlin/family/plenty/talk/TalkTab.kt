package family.plenty.talk

import org.fossify.phone.R

/** The four tabs along the bottom of Plenty Talk, in order. */
enum class TalkTab(val label: Int, val icon: Int, val iconOutline: Int, val layout: Int, val searchHint: Int) {
    HOME(R.string.talk_tab_home, R.drawable.talk_ic_home, R.drawable.talk_ic_home_outline, R.layout.talk_fragment_home, R.string.talk_search_everything),
    CALLS(R.string.talk_tab_calls, R.drawable.talk_ic_calls, R.drawable.talk_ic_calls_outline, R.layout.fragment_recents, R.string.talk_search_calls),
    MESSAGES(R.string.talk_tab_messages, R.drawable.talk_ic_messages, R.drawable.talk_ic_messages_outline, org.fossify.messages.R.layout.messages_view_conversations, R.string.talk_search_messages),
    CONTACTS(R.string.talk_tab_contacts, R.drawable.ic_person_vector, R.drawable.ic_person_outline_vector, R.layout.fragment_contacts, R.string.talk_search_contacts);
}
