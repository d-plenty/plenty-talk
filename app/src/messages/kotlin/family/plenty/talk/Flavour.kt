package family.plenty.talk

/** Which Plenty app this build is (one codebase: Talk, Phone, Messages, Contacts). */
object Flavour {
    const val NAME = "messages"
    /** Calls, the dialler and the call log are part of this app. */
    const val calls = false
    val tabs = listOf(TalkTab.HOME, TalkTab.MESSAGES, TalkTab.CONTACTS)
}
