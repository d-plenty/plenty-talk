package org.plentysoftware.talk.texting

import android.view.View

/**
 * Plenty Talk and Plenty Phone share this code; only Talk has texting. Everything about texting that the
 * shared code needs goes through the `Texting` object, which Talk's build fills in (src/talk) and Phone's
 * build leaves empty (src/phone). See also [TextingTab].
 */

/** A conversation as Home shows it. */
data class HomeText(
    val threadId: Long,
    val title: String,
    val snippet: String,
    val dateMs: Long,
    val read: Boolean,
    val photoUri: String,
)

/** The Messages tab, as the main screen drives it. */
interface TextingTab {
    val view: View
    var onUnreadCountChanged: ((Int) -> Unit)?
    fun start()
    fun onResume()
    fun onPause()
    fun onDestroy()
    fun onActivityResult(requestCode: Int, resultCode: Int)
    fun finishActMode()
    fun onSearchQueryChanged(text: String)
    fun onSearchClosed()
}
