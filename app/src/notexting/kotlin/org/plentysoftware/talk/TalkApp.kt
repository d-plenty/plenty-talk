package org.plentysoftware.talk

/** Plenty Phone's application: Fossify's plain one (Plenty Talk's builds on Messages', see src/talk). */
class TalkApp : org.fossify.commons.FossifyApp() {
    override fun onCreate() {
        super.onCreate()
        // Move your data (Settings > Your data)
        TalkData.register(this)
        org.plentysoftware.talk.bin.CallBin.register()
        TalkSync.setUp(this)
    }
}
