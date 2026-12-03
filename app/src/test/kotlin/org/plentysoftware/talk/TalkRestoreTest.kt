package org.plentysoftware.talk

import android.provider.CallLog
import android.provider.ContactsContract.CommonDataKinds
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Your own contacts, calls and texts coming back (TalkRestore): matching what's still on the phone, and reading what was sent. */
class TalkRestoreTest {
    private fun obj(s: String) = Json.parseToJsonElement(s) as JsonObject

    @Test
    fun theSameNumberWrittenTwoWaysIsTheSameNumber() {
        assertEquals(TalkRestore.digits("0400 111 222"), TalkRestore.digits("+61 400 111 222"))
        assertEquals(TalkRestore.digits("(07) 4700 1234"), TalkRestore.digits("+61 7 4700 1234"))
        assertNotEquals(TalkRestore.digits("0400 111 222"), TalkRestore.digits("0400 111 223"))
        assertEquals("", TalkRestore.digits("Private"))
    }

    @Test
    fun aContactIsMatchedByNameAndNumbersInAnyOrder() {
        val a = TalkRestore.key("Sam", "Smith", listOf("0400 111 222", "07 4700 1234"), emptyList())
        val b = TalkRestore.key("sam ", "SMITH", listOf("+61 7 4700 1234", "+61400111222"), listOf("sam@example.com"))
        assertEquals(a, b)
        // a different number: a different contact (two Sams aren't made one)
        assertNotEquals(a, TalkRestore.key("Sam", "Smith", listOf("0400 111 999"), emptyList()))
        // no numbers: the emails say who it is
        assertEquals(
            TalkRestore.key("Sam", "", emptyList(), listOf("Sam@Example.com")),
            TalkRestore.key("Sam", "", emptyList(), listOf("sam@example.com ")),
        )
    }

    @Test
    fun aNameIsReadWhicheverWayItWasSent() {
        assertEquals("Sam" to "Smith", TalkRestore.names(obj("""{"name":{"given":"Sam","family":"Smith","display":"Sam Smith"}}""")))
        // the web page and older phones send only the name to show
        assertEquals("Aunty" to "May", TalkRestore.names(obj("""{"name":{"display":"Aunty May"}}""")))
        assertEquals("From your old phone (contact)".substringBeforeLast(' ') to "(contact)", TalkRestore.names(obj("""{"name":{"display":"From your old phone (contact)"}}""")))
        assertEquals("Sam" to "", TalkRestore.names(obj("""{"name":"Sam"}""")))
        assertEquals("" to "", TalkRestore.names(obj("""{"phones":[]}""")))
    }

    @Test
    fun aContactSentFromThePhoneMatchesItselfAfterwards() {
        // what TalkSync sends for a contact, read back, gives the same match key as the contact on the phone
        val sent = obj("""{"name":{"given":"Sam","family":"Smith","display":"Sam Smith"},"phones":[{"type":"mobile","number":"0400 111 222"}],"emails":[]}""")
        val (given, family) = TalkRestore.names(sent)
        assertEquals(
            TalkRestore.key("Sam", "Smith", listOf("0400 111 222"), emptyList()),
            TalkRestore.key(given, family, listOf("0400 111 222"), emptyList()),
        )
    }

    @Test
    fun kindsComeBackAsThePhonesOwn() {
        for (t in listOf(CommonDataKinds.Phone.TYPE_MOBILE, CommonDataKinds.Phone.TYPE_HOME, CommonDataKinds.Phone.TYPE_WORK, CommonDataKinds.Phone.TYPE_MAIN)) {
            assertEquals(t, TalkRestore.phoneTypeOf(TalkRecords.phoneType(t, "")).first)
        }
        assertEquals(CommonDataKinds.Phone.TYPE_CUSTOM to "Nan's", TalkRestore.phoneTypeOf(TalkRecords.phoneType(CommonDataKinds.Phone.TYPE_CUSTOM, "Nan's")))
        assertEquals(CommonDataKinds.Phone.TYPE_OTHER, TalkRestore.phoneTypeOf("other").first)
        for (t in listOf(CommonDataKinds.Email.TYPE_HOME, CommonDataKinds.Email.TYPE_WORK, CommonDataKinds.Email.TYPE_OTHER)) {
            assertEquals(t, TalkRestore.kindTypeOf(TalkRecords.kindType(t, "")).first)
        }
        assertEquals(0 to "Uni", TalkRestore.kindTypeOf(TalkRecords.kindType(0, "Uni")))
    }

    @Test
    fun callsComeBackAsTheSameKind() {
        for (t in listOf(CallLog.Calls.INCOMING_TYPE, CallLog.Calls.OUTGOING_TYPE, CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE, CallLog.Calls.VOICEMAIL_TYPE)) {
            assertEquals(t, TalkRestore.callTypeOf(TalkRecords.callType(t)))
        }
        assertEquals(CallLog.Calls.INCOMING_TYPE, TalkRestore.callTypeOf("something new"))
    }
}
