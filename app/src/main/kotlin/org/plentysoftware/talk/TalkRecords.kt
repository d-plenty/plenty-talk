package org.plentysoftware.talk

import android.provider.CallLog
import android.provider.ContactsContract.CommonDataKinds

/** How the phone's own kinds of numbers, addresses and calls are written in what's sent to Plenty Connect. */
object TalkRecords {
    fun phoneType(type: Int, label: String) = when (type) {
        CommonDataKinds.Phone.TYPE_MOBILE -> "mobile"
        CommonDataKinds.Phone.TYPE_HOME -> "home"
        CommonDataKinds.Phone.TYPE_WORK, CommonDataKinds.Phone.TYPE_WORK_MOBILE -> "work"
        CommonDataKinds.Phone.TYPE_MAIN -> "main"
        CommonDataKinds.Phone.TYPE_CUSTOM -> label.ifEmpty { "other" }
        else -> "other"
    }

    /** Emails and addresses share their kinds: home, work, or your own label. */
    fun kindType(type: Int, label: String) = when (type) {
        1 -> "home"
        2 -> "work"
        0 -> label.ifEmpty { "other" }
        else -> "other"
    }

    fun callType(type: Int) = when (type) {
        CallLog.Calls.INCOMING_TYPE, CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> "incoming"
        CallLog.Calls.OUTGOING_TYPE -> "outgoing"
        CallLog.Calls.MISSED_TYPE -> "missed"
        CallLog.Calls.REJECTED_TYPE -> "rejected"
        CallLog.Calls.BLOCKED_TYPE -> "blocked"
        CallLog.Calls.VOICEMAIL_TYPE -> "voicemail"
        else -> "incoming"
    }
}
