package org.plentysoftware.talk.bin

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.provider.CallLog.Calls
import org.plentysoftware.bin.PlentyBin
import org.fossify.phone.models.RecentCall
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

/** Deleted calls go to the recycle bin (one entry per row you deleted) and can be put back into the call history. */
object CallBin {
    const val KIND = "call"

    fun register() {
        PlentyBin.restorers[KIND] = { c, e -> restore(c, e) }
    }

    /** [rows] are the rows deleted; each may stand for several grouped calls. */
    fun keep(context: Context, rows: List<RecentCall>) {
        rows.forEach { row ->
            val calls = listOf(row) + (row.groupedCalls ?: emptyList()).filter { it.id != row.id }
            val a = JSONArray()
            calls.forEach {
                a.put(JSONObject().put("number", it.phoneNumber).put("type", it.type).put("date", it.startTS).put("duration", it.duration).put("name", it.name))
            }
            val title = row.name.ifBlank { row.phoneNumber }
            val detail = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(row.startTS)) +
                if (calls.size > 1) " (${calls.size})" else ""
            PlentyBin.put(context, KIND, title, detail, a.toString())
        }
    }

    /** Clearing the whole call history: every call, as one entry in the bin. */
    fun keepAll(context: Context, rows: List<RecentCall>) {
        val calls = rows.flatMap { row -> listOf(row) + (row.groupedCalls ?: emptyList()).filter { it.id != row.id } }.distinctBy { it.id }
        if (calls.isEmpty()) return
        val a = JSONArray()
        calls.forEach {
            a.put(JSONObject().put("number", it.phoneNumber).put("type", it.type).put("date", it.startTS).put("duration", it.duration).put("name", it.name))
        }
        PlentyBin.put(context, KIND, context.getString(org.fossify.phone.R.string.ts_bin_all_calls), context.resources.getQuantityString(org.fossify.phone.R.plurals.ts_bin_calls, calls.size, calls.size), a.toString())
    }

    @SuppressLint("MissingPermission")
    fun restore(context: Context, e: PlentyBin.Entry): Boolean {
        val a = JSONArray(e.data)
        val values = (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            ContentValues().apply {
                put(Calls.NUMBER, o.getString("number"))
                put(Calls.TYPE, o.getInt("type"))
                put(Calls.DATE, o.getLong("date"))
                put(Calls.DURATION, o.getInt("duration"))
                put(Calls.CACHED_NAME, o.optString("name"))
            }
        }.toTypedArray()
        return context.contentResolver.bulkInsert(Calls.CONTENT_URI, values) == values.size
    }
}
