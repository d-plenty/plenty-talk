package org.plentysoftware.talk

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.Telephony
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.helpers.PERMISSION_READ_CALL_LOG
import org.fossify.commons.helpers.PERMISSION_READ_SMS
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.phone.R
import org.fossify.phone.activities.SimpleActivity
import org.plentysoftware.settings.PlentySettingsScreen
import org.plentysoftware.settings.SettingsPage
import org.plentysoftware.settings.SettingsRow
import org.plentysoftware.settings.SettingsSection
import org.plentysoftware.talk.texting.Texting

/**
 * Calls and texts with one person, together and newest first (6 Dec 2026), opened from their contact page. A call
 * rings them back; a text opens the conversation. Only what this app can see (Talk: both; Phone: calls; Messages:
 * texts).
 */
class TimelineActivity : SimpleActivity() {
    private lateinit var screen: PlentySettingsScreen
    private var items: List<Item>? = null

    private class Item(val at: Long, val text: String, val call: Boolean, val number: String, val threadId: Long)

    override fun onCreate(savedInstanceState: Bundle?) {
        intent.putExtra(PlentySettingsScreen.EXTRA_PAGE, PAGE)
        super.onCreate(savedInstanceState)
        screen = PlentySettingsScreen(this, { page() })
        screen.onCreate()
        load()
    }

    override fun onResume() {
        super.onResume()
        screen.onResume()
    }

    private val name get() = intent.getStringExtra("name").orEmpty()
    private val numbers get() = intent.getStringArrayExtra("numbers")?.filter { it.isNotBlank() }.orEmpty()

    private fun same(a: String?, b: String) = a != null && a.filter { it.isDigit() }.takeLast(9).let { it.length >= 6 && it == b.filter { c -> c.isDigit() }.takeLast(9) }

    private fun load() = ensureBackgroundThread {
        val out = ArrayList<Item>()
        val wanted = numbers
        if (Flavour.calls && hasPermission(PERMISSION_READ_CALL_LOG)) try {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE, CallLog.Calls.DURATION),
                null, null, "${CallLog.Calls.DATE} DESC LIMIT 2000"
            )?.use { c ->
                while (c.moveToNext()) {
                    val n = c.getString(0) ?: continue
                    if (wanted.none { same(n, it) }) continue
                    val kind = when (c.getInt(2)) {
                        CallLog.Calls.INCOMING_TYPE -> getString(R.string.ts_timeline_in)
                        CallLog.Calls.OUTGOING_TYPE -> getString(R.string.ts_timeline_out)
                        CallLog.Calls.MISSED_TYPE -> getString(R.string.ts_timeline_missed)
                        else -> getString(R.string.ts_timeline_call)
                    }
                    val secs = c.getLong(3)
                    val length = if (secs > 0) " · " + android.text.format.DateUtils.formatElapsedTime(secs) else ""
                    out.add(Item(c.getLong(1), "📞 $kind$length", true, n, 0))
                }
            }
        } catch (_: Exception) {
        }
        if (Texting.available && hasPermission(PERMISSION_READ_SMS)) try {
            contentResolver.query(
                Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.DATE, Telephony.Sms.TYPE, Telephony.Sms.BODY, Telephony.Sms.THREAD_ID),
                null, null, "${Telephony.Sms.DATE} DESC LIMIT 4000"
            )?.use { c ->
                while (c.moveToNext()) {
                    val n = c.getString(0) ?: continue
                    if (wanted.none { same(n, it) }) continue
                    val mine = c.getInt(2) != Telephony.Sms.MESSAGE_TYPE_INBOX
                    val body = c.getString(3).orEmpty().replace('\n', ' ').take(140)
                    out.add(Item(c.getLong(1), "💬 " + (if (mine) getString(R.string.ts_timeline_you) + " " else "") + body, false, n, c.getLong(4)))
                }
            }
        } catch (_: Exception) {
        }
        runOnUiThread {
            items = out.sortedByDescending { it.at }.take(500)
            if (!isDestroyed) screen.draw()
        }
    }

    private fun page(): SettingsPage {
        val list = items
        val rows: List<SettingsRow> = when {
            list == null -> listOf(SettingsRow.Note(getString(org.fossify.commons.R.string.loading)))
            list.isEmpty() -> listOf(SettingsRow.Note(getString(R.string.ts_timeline_none)))
            else -> list.map { i ->
                SettingsRow.Action(i.text, value = { org.plentysoftware.ui.PlentyUi.ago(this, i.at).toString() }) {
                    if (i.call) {
                        try {
                            startActivity(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", i.number, null)).setPackage(packageName))
                        } catch (_: Exception) {
                        }
                    } else {
                        Texting.openThread(this, i.threadId, name)
                    }
                }
            }
        }
        return SettingsPage(PAGE, name.ifEmpty { getString(R.string.ts_timeline) }, org.fossify.commons.R.drawable.plenty_ic_call, getString(R.string.ts_timeline_desc), listOf(SettingsSection(null, rows)))
    }

    companion object {
        const val PAGE = "timeline"
    }
}
