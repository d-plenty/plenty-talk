package org.plentysoftware.talk

/**
 * Plenty Talk's application. Messages' application already does what the whole app needs at start
 * (watches contacts so message names stay right, re-schedules scheduled messages, app lock); Phone and
 * Contacts used Fossify's plain one, so Talk builds on Messages'.
 */
class TalkApp : org.fossify.messages.App() {
    override fun onCreate() {
        super.onCreate()
        // Move your data (Settings > Your data)
        TalkData.register(this)
        org.plentysoftware.talk.bin.CallBin.register()
        TalkSync.setUp(this)
        org.plentysoftware.bin.PlentyBin.otherBins.add(getString(org.fossify.phone.R.string.talk_deleted_texts) to { a -> org.plentysoftware.talk.texting.Texting.openRecycleBin(a) })
    }
}
