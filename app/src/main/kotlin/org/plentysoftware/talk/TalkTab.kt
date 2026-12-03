package org.plentysoftware.talk

import org.fossify.phone.R

/** The tabs along the bottom, in order (each app shows the ones it has, see Flavour). */
enum class TalkTab(val label: Int, val icon: Int, val iconOutline: Int, val layout: Int, val searchHint: Int) {
    CALLS(R.string.talk_tab_calls, R.drawable.talk_ic_calls, R.drawable.talk_ic_calls_outline, R.layout.fragment_recents, R.string.talk_search_calls),
    MESSAGES(R.string.talk_tab_messages, R.drawable.talk_ic_messages, R.drawable.talk_ic_messages_outline, org.plentysoftware.talk.texting.Texting.tabLayout, R.string.talk_search_messages),
    CONTACTS(R.string.talk_tab_contacts, R.drawable.ic_person_vector, R.drawable.ic_person_outline_vector, R.layout.fragment_contacts, R.string.talk_search_contacts);
}
