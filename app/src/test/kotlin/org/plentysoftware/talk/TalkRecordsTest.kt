package org.plentysoftware.talk

import android.provider.CallLog
import android.provider.ContactsContract.CommonDataKinds
import org.junit.Assert.assertEquals
import org.junit.Test

/** What's sent to Plenty Connect says each number, address and call the way the web page and the other phones read it. */
class TalkRecordsTest {
    @Test
    fun phoneNumbersKeepTheirKind() {
        assertEquals("mobile", TalkRecords.phoneType(CommonDataKinds.Phone.TYPE_MOBILE, ""))
        assertEquals("home", TalkRecords.phoneType(CommonDataKinds.Phone.TYPE_HOME, ""))
        assertEquals("work", TalkRecords.phoneType(CommonDataKinds.Phone.TYPE_WORK, ""))
        assertEquals("work", TalkRecords.phoneType(CommonDataKinds.Phone.TYPE_WORK_MOBILE, ""))
        assertEquals("main", TalkRecords.phoneType(CommonDataKinds.Phone.TYPE_MAIN, ""))
        assertEquals("Nan's", TalkRecords.phoneType(CommonDataKinds.Phone.TYPE_CUSTOM, "Nan's"))
        assertEquals("other", TalkRecords.phoneType(CommonDataKinds.Phone.TYPE_CUSTOM, ""))
        assertEquals("other", TalkRecords.phoneType(CommonDataKinds.Phone.TYPE_PAGER, ""))
    }

    @Test
    fun emailsAndAddressesKeepTheirKind() {
        assertEquals("home", TalkRecords.kindType(CommonDataKinds.Email.TYPE_HOME, ""))
        assertEquals("work", TalkRecords.kindType(CommonDataKinds.Email.TYPE_WORK, ""))
        assertEquals("Uni", TalkRecords.kindType(CommonDataKinds.Email.TYPE_CUSTOM, "Uni"))
        assertEquals("other", TalkRecords.kindType(CommonDataKinds.Email.TYPE_OTHER, ""))
        assertEquals("home", TalkRecords.kindType(CommonDataKinds.StructuredPostal.TYPE_HOME, ""))
        assertEquals("work", TalkRecords.kindType(CommonDataKinds.StructuredPostal.TYPE_WORK, ""))
    }

    @Test
    fun everyKindOfCall() {
        assertEquals("incoming", TalkRecords.callType(CallLog.Calls.INCOMING_TYPE))
        assertEquals("incoming", TalkRecords.callType(CallLog.Calls.ANSWERED_EXTERNALLY_TYPE))
        assertEquals("outgoing", TalkRecords.callType(CallLog.Calls.OUTGOING_TYPE))
        assertEquals("missed", TalkRecords.callType(CallLog.Calls.MISSED_TYPE))
        assertEquals("rejected", TalkRecords.callType(CallLog.Calls.REJECTED_TYPE))
        assertEquals("blocked", TalkRecords.callType(CallLog.Calls.BLOCKED_TYPE))
        assertEquals("voicemail", TalkRecords.callType(CallLog.Calls.VOICEMAIL_TYPE))
        assertEquals("incoming", TalkRecords.callType(99))
    }
}
