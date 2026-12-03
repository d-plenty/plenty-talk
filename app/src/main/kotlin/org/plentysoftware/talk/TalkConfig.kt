package org.plentysoftware.talk

import android.content.Context

/** Plenty Talk's own settings (Phone's, Messages' and Contacts' are in their Config classes, same file). */
class TalkConfig(context: Context) {
    private val prefs = context.getSharedPreferences("Prefs", Context.MODE_PRIVATE)

    /** Tabs turned off in Tabs settings. One tab always stays. */
    var hiddenTabs: Set<TalkTab>
        get() = prefs.getStringSet(HIDDEN_TABS, emptySet())!!.mapNotNull { name -> TalkTab.entries.find { it.name == name } }.toSet()
        set(value) = prefs.edit().putStringSet(HIDDEN_TABS, value.map { it.name }.toSet()).apply()

    val shownTabs get() = Flavour.tabs.filter { it !in hiddenTabs }.ifEmpty { Flavour.tabs.take(1) }

    /** The tab the app opens on, or null for where it was left. */
    var startTab: TalkTab?
        get() = prefs.getString(START_TAB, Flavour.tabs.first().name)?.let { name -> TalkTab.entries.find { it.name == name } }
        set(value) = prefs.edit().putString(START_TAB, value?.name ?: LAST_USED).apply()

    var lastTab: TalkTab
        get() = prefs.getString(LAST_TAB, null)?.let { name -> TalkTab.entries.find { it.name == name } } ?: Flavour.tabs.first()
        set(value) = prefs.edit().putString(LAST_TAB, value.name).apply()

    var showNeedsYou: Boolean
        get() = prefs.getBoolean(SHOW_NEEDS_YOU, true)
        set(value) = prefs.edit().putBoolean(SHOW_NEEDS_YOU, value).apply()


    companion object {
        private const val HIDDEN_TABS = "talk_hidden_tabs"
        private const val START_TAB = "talk_start_tab"
        private const val LAST_TAB = "talk_last_tab"
        private const val LAST_USED = "last_used"
        private const val SHOW_NEEDS_YOU = "talk_show_needs_you"
    }
}

val Context.talkConfig get() = TalkConfig(this)
