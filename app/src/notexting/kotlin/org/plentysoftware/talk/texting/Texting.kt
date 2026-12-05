package org.plentysoftware.talk.texting

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.view.View
import org.plentysoftware.settings.SettingsPage
import org.plentysoftware.settings.SettingsRow
import org.plentysoftware.settings.SettingsSection
import org.fossify.phone.activities.SimpleActivity

/** Plenty Phone has no texting: everything here is empty (Plenty Talk's version is in src/talk). */
object Texting {
    const val available = false
    const val tabLayout = 0
    const val MESSAGES_PAGE = "messages"

    fun setupTab(activity: SimpleActivity, view: View) {}

    fun tab(view: View?): TextingTab? = null
    fun conversations(context: Context): List<HomeText> = emptyList()
    fun openThread(activity: Activity, threadId: Long, title: String) {}
    fun textNumber(activity: Activity, number: String) {
        try {
            activity.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))))
        } catch (_: Exception) {
        }
    }
    fun openArchived(activity: Activity) {}
    fun openRecycleBin(activity: Activity) {}
    fun archiveAvailable(context: Context) = false
    fun recycleBinOn(context: Context) = false
    fun backupTexts(context: Context): ByteArray? = null

    // settings
    fun page(activity: SimpleActivity, id: String, redraw: () -> Unit): SettingsPage? = null
    fun mainRows(activity: SimpleActivity): List<SettingsRow> = emptyList()
    fun blockingSection(activity: SimpleActivity, redraw: () -> Unit): org.plentysoftware.settings.SettingsSection? = null
    fun isDefaultTexting(context: Context) = false
    fun notificationRows(activity: SimpleActivity): List<SettingsRow> = emptyList()
    fun notificationSection(activity: SimpleActivity, redraw: () -> Unit): SettingsSection? = null
    fun defaultRow(activity: SimpleActivity): SettingsRow? = null
    fun onResult(activity: SimpleActivity, requestCode: Int, resultCode: Int, data: android.content.Intent?, redraw: () -> Unit): Boolean = false
    fun onDefaultAnswer(activity: SimpleActivity, requestCode: Int): Boolean = false
    fun dataSection(activity: SimpleActivity, launchExport: (String) -> Unit, launchImport: () -> Unit): SettingsSection? = null
    fun refreshCounts(context: Context) {}
    fun exportTo(activity: SimpleActivity, uri: Uri) {}
    fun importFrom(activity: SimpleActivity, uri: Uri) {}
}
