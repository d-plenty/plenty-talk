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
- **F-Droid**: add the repo `https://d-plenty.github.io/plenty-talk/fdroid/repo`.
- **GitHub**: download the APK from [Releases](https://github.com/d-plenty/plenty-talk/releases).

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
