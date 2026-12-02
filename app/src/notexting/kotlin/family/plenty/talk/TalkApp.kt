package family.plenty.talk

/** Plenty Phone's application: Fossify's plain one (Plenty Talk's builds on Messages', see src/talk). */
class TalkApp : org.fossify.commons.FossifyApp() {
    override fun onCreate() {
        super.onCreate()
        // Move your data (Settings > Your data)
        TalkData.register(this)
        family.plenty.talk.bin.CallBin.register()
        TalkSync.setUp(this)
    }
}
