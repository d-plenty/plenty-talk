package family.plenty.talk

/** Which Plenty app this build is (one codebase: Talk, Phone, Messages, Contacts). */
object Flavour {
    const val NAME = "talk"
    /** Calls, the dialler and the call log are part of this app. */
    const val calls = true
    val tabs = listOf(TalkTab.HOME, TalkTab.CALLS, TalkTab.MESSAGES, TalkTab.CONTACTS)
}
