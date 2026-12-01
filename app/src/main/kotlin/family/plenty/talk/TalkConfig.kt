package family.plenty.talk

import android.content.Context

/** Plenty Talk's own settings (Phone's, Messages' and Contacts' are in their Config classes, same file). */
class TalkConfig(context: Context) {
    private val prefs = context.getSharedPreferences("Prefs", Context.MODE_PRIVATE)

    /** Tabs turned off in Home and tabs. Home can't be turned off. */
    var hiddenTabs: Set<TalkTab>
        get() = prefs.getStringSet(HIDDEN_TABS, emptySet())!!.mapNotNull { name -> TalkTab.entries.find { it.name == name } }.toSet() - TalkTab.HOME
        set(value) = prefs.edit().putStringSet(HIDDEN_TABS, (value - TalkTab.HOME).map { it.name }.toSet()).apply()

    val shownTabs get() = TalkTab.entries.filter { it !in hiddenTabs && (it != TalkTab.MESSAGES || family.plenty.talk.texting.Texting.available) }

    /** The tab the app opens on, or null for where it was left. */
    var startTab: TalkTab?
        get() = prefs.getString(START_TAB, TalkTab.HOME.name)?.let { name -> TalkTab.entries.find { it.name == name } }
        set(value) = prefs.edit().putString(START_TAB, value?.name ?: LAST_USED).apply()

    var lastTab: TalkTab
        get() = prefs.getString(LAST_TAB, null)?.let { name -> TalkTab.entries.find { it.name == name } } ?: TalkTab.HOME
        set(value) = prefs.edit().putString(LAST_TAB, value.name).apply()

    var showNeedsYou: Boolean
        get() = prefs.getBoolean(SHOW_NEEDS_YOU, true)
        set(value) = prefs.edit().putBoolean(SHOW_NEEDS_YOU, value).apply()

    var recentCount: Int
        get() = prefs.getInt(RECENT_COUNT, 8)
        set(value) = prefs.edit().putInt(RECENT_COUNT, value).apply()

    companion object {
        private const val HIDDEN_TABS = "talk_hidden_tabs"
        private const val START_TAB = "talk_start_tab"
        private const val LAST_TAB = "talk_last_tab"
        private const val LAST_USED = "last_used"
        private const val SHOW_NEEDS_YOU = "talk_show_needs_you"
        private const val RECENT_COUNT = "talk_recent_count"
    }
}

val Context.talkConfig get() = TalkConfig(this)
