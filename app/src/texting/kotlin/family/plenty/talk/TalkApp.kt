package family.plenty.talk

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
        family.plenty.talk.bin.CallBin.register()
        TalkSync.setUp(this)
        family.plenty.bin.PlentyBin.otherBins.add(getString(org.fossify.phone.R.string.talk_deleted_texts) to { a -> family.plenty.talk.texting.Texting.openRecycleBin(a) })
    }
}
