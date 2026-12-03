<p align="center">
  <img src="docs/icon.svg" width="112" alt="Plenty Talk icon">
</p>

<h1 align="center">Plenty Talk</h1>

<p align="center">
  <strong>Calls, texts and contacts in one app.</strong><br>
  Free and open source, for Android. Private by design: no account, no ads, no tracking.
</p>

<p align="center">
  <a href="https://github.com/d-plenty/plenty-talk/releases"><img alt="Testing version" src="https://img.shields.io/github/v/release/d-plenty/plenty-talk?include_prereleases&label=testing&color=ffcd00"></a>
  <img alt="Android 8.0 or newer" src="https://img.shields.io/badge/Android-8.0%2B-0B6E4F">
  <img alt="Licence: GPL-3.0" src="https://img.shields.io/badge/licence-GPL--3.0-0F1F3A">
  <img alt="No account, no ads, no tracking" src="https://img.shields.io/badge/no%20account%20·%20no%20ads%20·%20no%20tracking-grey">
</p>

<p align="center">
  <a href="https://github.com/d-plenty/plenty-talk/releases/latest"><img alt="Download the APK from GitHub" src="docs/badge-download-apk.svg" height="54"></a>
  <a href="https://d-plenty.github.io/plenty-fdroid/talk/#install"><img alt="Get it on F-Droid from the Plenty Apps repo" src="docs/badge-fdroid.svg" height="54"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/d-plenty/plenty-talk"><img alt="Get it on Obtainium" src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="62"></a>
</p>

<p align="center">
  <a href="#install">Get it</a> ·
  <a href="#what-it-does">What it does</a> ·
  <a href="#making-it-your-default-app">Default app</a> ·
  <a href="#build">Build it</a> ·
  <a href="#privacy">Privacy</a> ·
  <a href="SECURITY.md">Security</a> ·
  <a href="https://d-plenty.github.io/plenty-fdroid/talk/">Website</a> ·
  <a href="#part-of-plenty-apps">All Plenty apps</a>
</p>


Plenty Talk puts your calls, texts and contacts together in one calm, private app. Everything stays on your phone, and it can sync with your household's own Plenty Connect server.

> **Testing.** Plenty Talk is in testing (versions 0.x; the badge above shows the newest). It works, but expect rough edges, and back up anything important. Releases marked "(testing)" may not have been tried on a phone yet.

## What it does

- **Three tabs**: Calls, Messages and Contacts, in a coloured bar at the bottom.
- **Pinned people**: Up to 8 favourites at the top, one tap to call or text.
- **Needs you**: Missed calls and unread texts you haven't got back to yet, first.
- **Calls**: A full dialler, speed dial, call back, text, call details and blocking.
- **Messages**: Texts and picture messages, archive, recycle bin, scheduled messages and an app lock.
- **Contacts**: Every account in one list (this phone, DAVx⁵, Google and more), private contacts and groups.
- **Family contacts**: The household's contacts from Plenty Connect, in a Family group, kept in step both ways.
- **Recycle bin**: Deleted contacts (with their photos), calls and texts wait 30 days, in one bin shared with Plenty Phone, Messages and Contacts.
- **Share by QR code**: Show a contact as a QR code any phone's camera can read; bigger things go over Wi-Fi, encrypted.
- **Plenty Connect**: sync and back up with your household's own server, over an encrypted link. Scan its QR code once and every Plenty app on the phone can join; an app installed later says Welcome back and joins with a tap. Syncs every 15 minutes (or as often as you pick) and a few seconds after you change something.
- **Move your data**: back up to a folder you pick, or send it to another phone by QR code over Wi-Fi.
- **Make it yours** and **Accessibility**: its own colours or the Plenty Apps family colours, any colour from a wheel, corners, spacing, date format, light, dark or true black, text size, contrast and more.
- **Privacy and security**: App lock (fingerprint, PIN or pattern) and Hide from screenshots.
- **For tinkerers**: save your settings as a readable JSON file, bring them into another phone, and see exactly what the app stores.

### Making it your default app

On Android 15 and newer, apps that didn't come from a big app store need one extra step: Settings → Apps → Plenty Talk → ⋮ (top right) → **Allow restricted settings**. Then choose it under Settings → Apps → Default apps.

## Install

| | |
|---|---|
| **F-Droid** (recommended) | Add the Plenty Apps repo: on your phone, open [https://d-plenty.github.io/plenty-fdroid/talk/](https://d-plenty.github.io/plenty-fdroid/talk/) and tap **Add the Plenty Apps repo**, or in F-Droid go to Settings → Repositories → + and paste the link below. Then search for Plenty Talk. |
| **Obtainium** | [Add Plenty Talk to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/d-plenty/plenty-talk), or add `https://github.com/d-plenty/plenty-talk`. |
| **APK** | Download it from [Releases](https://github.com/d-plenty/plenty-talk/releases/latest). |

```
https://d-plenty.github.io/plenty-fdroid/repo?fingerprint=DA44D65827E471D60B6237021C0DF362D208F990466E1C71A360FDCD469E2A87
```

Every Plenty app is signed with the same key, so all three give you exactly the same app. To check you have the
real thing (SHA-256):

- App signing certificate: `1A:5E:1A:45:D5:A3:11:F2:80:6E:65:D2:73:CE:D9:68:AE:A7:37:F7:D7:0C:9C:5C:8E:B4:BF:E6:2A:45:D8:3B`
- F-Droid repo key: `DA:44:D6:58:27:E4:71:D6:0B:62:37:02:1C:0D:F3:62:D2:08:F9:90:46:6E:1C:71:A3:60:FD:CD:46:9E:2A:87`

## Build

One codebase makes four apps: Plenty Talk, [Plenty Phone](https://github.com/d-plenty/plenty-phone),
[Plenty Messages](https://github.com/d-plenty/plenty-messages) and [Plenty Contacts](https://github.com/d-plenty/plenty-contacts)
(the `talk`, `phone`, `messages` and `contacts` flavours). Raising a version in `gradle.properties` on `main` makes that
app's release.

```
git clone --recurse-submodules https://github.com/d-plenty/plenty-talk
cd plenty-talk
./gradlew :app:assembleFossTalkDebug
```

## Credits

Built on [Fossify Phone](https://github.com/FossifyOrg/Phone), [Fossify Messages](https://github.com/FossifyOrg/Messages) and [Fossify Contacts](https://github.com/FossifyOrg/Contacts) (GPL-3.0). Thank you to the Fossify team and everyone who worked on Simple Mobile Tools before them.

## Privacy

No ads, no account, no analytics, no tracking. Your data stays on your phone, and on your own Plenty Connect server if you join one.

## Part of Plenty Apps

<p align="center"><a href="https://d-plenty.github.io/plenty-fdroid/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/plenty-apps-logo.svg" width="300" alt="Plenty Apps"></a></p>

<p align="center">A family of free, open-source, local-first Android apps. Private by design, open for anyone to
check, and built to keep working for years without anyone's cloud.</p>

<p align="center"><a href="https://d-plenty.github.io/plenty-fdroid/phone/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/phone.svg" width="52" alt="Plenty Phone" title="Plenty Phone"></a> <a href="https://d-plenty.github.io/plenty-fdroid/messages/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/messages.svg" width="52" alt="Plenty Messages" title="Plenty Messages"></a> <a href="https://d-plenty.github.io/plenty-fdroid/contacts/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/contacts.svg" width="52" alt="Plenty Contacts" title="Plenty Contacts"></a> <a href="https://d-plenty.github.io/plenty-fdroid/calendar/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/calendar.svg" width="52" alt="Plenty Calendar" title="Plenty Calendar"></a> <a href="https://d-plenty.github.io/plenty-fdroid/notes/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/notes.svg" width="52" alt="Plenty Notes" title="Plenty Notes"></a> <a href="https://d-plenty.github.io/plenty-fdroid/to-do/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/to-do.svg" width="52" alt="Plenty To Do" title="Plenty To Do"></a> <a href="https://d-plenty.github.io/plenty-fdroid/clock/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/clock.svg" width="52" alt="Plenty Clock" title="Plenty Clock"></a> <a href="https://d-plenty.github.io/plenty-fdroid/calculator/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/calculator.svg" width="52" alt="Plenty Calculator" title="Plenty Calculator"></a> <a href="https://d-plenty.github.io/plenty-fdroid/voice-recorder/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/voice-recorder.svg" width="52" alt="Plenty Voice Recorder" title="Plenty Voice Recorder"></a> <a href="https://d-plenty.github.io/plenty-fdroid/wallet/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/wallet.svg" width="52" alt="Plenty Wallet" title="Plenty Wallet"></a> <a href="https://d-plenty.github.io/plenty-fdroid/maps/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/maps.svg" width="52" alt="Plenty Maps" title="Plenty Maps"></a> <a href="https://d-plenty.github.io/plenty-fdroid/connect/"><img src="https://d-plenty.github.io/plenty-fdroid/brand/icons/connect.svg" width="52" alt="Plenty Connect" title="Plenty Connect"></a></p>

<p align="center"><a href="https://d-plenty.github.io/plenty-fdroid/">See all the apps</a> · <a href="https://github.com/d-plenty/plenty-apps">The shared code</a></p>

## Licence

GPL-3.0. See [LICENSE](LICENSE).
