# Plenty Talk

Calls, texts and contacts in one app: Home, Calls, Messages and Contacts. Free, open source, no ads, no account.
Everything stays on your phone, and it can sync with your household's own Plenty Connect server.

> **Status: 0.1.0 is ready for testing.** Debug builds are on the Actions page; the first release comes soon.

## What it does

- **Home**: what needs you (missed calls you haven't returned, unread texts), up to 10 pinned people, and
  recent calls and texts together.
- **Calls**: tap a call for Call back, Text, Details and Block. Full dialler, speed dial, blocking.
- **Messages**: texts and picture messages, archive, recycle bin, scheduled messages, app lock.
- **Contacts**: every account's contacts (this phone, DAVx⁵, Google...), private contacts, groups.
- **Settings**: plain names with an ⓘ on every setting. Make it yours (top bar and accent colours, colour
  wheel, light, dark or true black) and Accessibility (text size, high contrast, reduce motion, ticks on switches).
- **Accounts and sync**: Plenty Connect (your household's own server: join by pointing the camera at its QR
  code), DAVx⁵ and other accounts.
- **Backups**: to a folder or cloud folder you pick, and to Plenty Connect, daily if you like.
- **Send once**: give a pinned person's details to someone as a QR code, Bluetooth, Quick Share or LocalSend.

## Install

- **Obtainium**: add `https://github.com/d-plenty/plenty-talk`.
- **F-Droid**: add the Plenty repo (all Plenty apps): `https://d-plenty.github.io/plenty-fdroid/repo?fingerprint=DA44D65827E471D60B6237021C0DF362D208F990466E1C71A360FDCD469E2A87`
- **GitHub**: download the APK from [Releases](https://github.com/d-plenty/plenty-talk/releases).

Signing certificate fingerprints (SHA-256), to check you have the real thing:

- App (all Plenty apps): `1A:5E:1A:45:D5:A3:11:F2:80:6E:65:D2:73:CE:D9:68:AE:A7:37:F7:D7:0C:9C:5C:8E:B4:BF:E6:2A:45:D8:3B`
- F-Droid repo: `DA:44:D6:58:27:E4:71:D6:0B:62:37:02:1C:0D:F3:62:D2:08:F9:90:46:6E:1C:71:A3:60:FD:CD:46:9E:2A:87`

Part of the Plenty family (Plenty Phone, Messages, Contacts, Calendar, Notes, To Do and Maps), all built on
[plenty-apps](https://github.com/d-plenty/plenty-apps).

## Build

```
git clone --recurse-submodules https://github.com/d-plenty/plenty-talk
cd plenty-talk
./gradlew :app:assembleFossDebug
```

## Credits

Built on [Fossify Phone](https://github.com/FossifyOrg/Phone), [Fossify Messages](https://github.com/FossifyOrg/Messages)
and [Fossify Contacts](https://github.com/FossifyOrg/Contacts) (GPL-3.0). Thank you to the Fossify team and everyone
who worked on Simple Mobile Tools before them.

## Licence

GPL-3.0. See [LICENSE](LICENSE).
