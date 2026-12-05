package org.plentysoftware.talk.calls

import android.app.Activity
import android.content.Context
import org.fossify.phone.R
import org.json.JSONObject
import org.plentysoftware.ui.showPlenty

/**
 * Calls extras (6 Dec 2026): silencing callers who aren't in your contacts, and a note on any call in your history.
 * Kept in their own small settings file, so they go with Export everything and the settings file.
 */
object CallExtras {
    private const val PREFS = "plenty_call_extras"
    private const val SILENCE_UNKNOWN = "silence_unknown"
    private const val NOTES = "call_notes"
    private const val MAX_NOTES = 2000

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Callers not in your contacts get through and show in your history, but don't ring (Android 10 and later). */
    fun silenceUnknown(context: Context) = prefs(context).getBoolean(SILENCE_UNKNOWN, false)
    fun setSilenceUnknown(context: Context, on: Boolean) = prefs(context).edit().putBoolean(SILENCE_UNKNOWN, on).apply()

    // ------------------------------------------------------------------ call notes

    private fun notes(context: Context): JSONObject = try {
        JSONObject(prefs(context).getString(NOTES, "{}") ?: "{}")
    } catch (_: Exception) {
        JSONObject()
    }

    /** The note on a call (by its call-history id and time, so a reused id never shows someone else's note). */
    fun note(context: Context, callId: Int, startTs: Long): String? =
        notes(context).optJSONObject(callId.toString())?.takeIf { it.optLong("at") == startTs }?.optString("text")?.ifEmpty { null }

    fun setNote(context: Context, callId: Int, startTs: Long, text: String?) {
        val all = notes(context)
        if (text.isNullOrBlank()) {
            all.remove(callId.toString())
        } else {
            all.put(callId.toString(), JSONObject().put("at", startTs).put("text", text.trim().take(1000)))
            // the oldest go first once there are lots
            if (all.length() > MAX_NOTES) {
                all.keys().asSequence().toList().sortedBy { all.optJSONObject(it)?.optLong("at") ?: 0L }.take(all.length() - MAX_NOTES).forEach { all.remove(it) }
            }
        }
        prefs(context).edit().putString(NOTES, all.toString()).apply()
    }

    /** Asks for (or changes, or clears) the note on a call. */
    fun editNote(activity: Activity, callId: Int, startTs: Long, done: () -> Unit) {
        val now = note(activity, callId, startTs).orEmpty()
        val dp = { v: Int -> org.plentysoftware.ui.PlentyUi.dp(activity, v) }
        val field = android.widget.EditText(activity).apply {
            setText(now)
            hint = activity.getString(R.string.ts_call_note_hint)
            minLines = 3
            gravity = android.view.Gravity.TOP
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        val box = android.widget.FrameLayout(activity).apply {
            setPadding(dp(24), dp(4), dp(24), 0)
            addView(field)
        }
        val b = androidx.appcompat.app.AlertDialog.Builder(activity).setTitle(R.string.ts_call_note)
            .setView(box)
            .setPositiveButton(org.fossify.commons.R.string.ok) { _, _ ->
                setNote(activity, callId, startTs, field.text.toString())
                done()
            }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
        if (now.isNotEmpty()) b.setNeutralButton(org.fossify.commons.R.string.delete) { _, _ ->
            setNote(activity, callId, startTs, null)
            done()
        }
        b.showPlenty(activity)
    }
}
