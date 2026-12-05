# Security and privacy

Plenty Talk is built on one rule: **your data is yours.** This page says exactly what that means, so you (or anyone)
can check it against the code.

## What it promises

- **No ads, no analytics, no tracking, no crash reporting, no account.** The app contains no advertising or
  analytics libraries and never talks to Plenty Apps or anyone else on its own.
- **Your data stays on the phone**, in the app's private storage, which other apps can't read.
- **No accidental cloud copies.** Android's cloud backup and device-to-device copy are switched off for the app
  (`allowBackup="false"` and `dataExtractionRules` excluding everything), so nothing ends up in Google's cloud.
  You move data yourself with *Move your data*, or through your own Plenty Connect server.
- **Encrypted when it leaves.** To a Plenty Connect server: every request is signed with a key made in the phone's
  hardware keystore (it can't be copied out), and the content is encrypted (P-256 key agreement, HKDF-SHA256,
  AES-256-GCM) to the server's key, which the phone checks against the fingerprint in the QR code. To another
  phone: encrypted with a one-time key that's only in the QR code, and only to a phone on the same Wi-Fi.
- **No plain http on the internet.** http:// is only used for addresses on your own network (192.168..., 10...,
  .local, Tailscale); anything going out to the internet must be https.
- **App lock**: fingerprint, PIN or pattern (Settings, Privacy and security). PINs and patterns are stored as a
  salted PBKDF2-SHA256 hash, not the PIN itself.
- **Hide from screenshots**: keeps the app out of screenshots, screen recordings and the recent-apps preview.
- **Only the permissions it needs**, each explained when it's asked for.
- **Settings files never hold secrets**: exporting your settings (Your data, Choose what to export, Settings) leaves
  out PINs, keys, tokens and passwords. *Move your data* is a full copy of everything, and says so before it goes;
  it offers a password, and sending it to a phone nearby is encrypted with a one-time key.
- **One-time codes** are copied to the clipboard only when you tap Copy, and marked sensitive so Android 13 and later
  keep them out of the clipboard preview. "Tidy away codes after a day" moves them to the recycle bin on the phone.
- **Voicemail transcription happens on the phone**: the audio is decoded in the app and handed to Android's on-device
  speech recogniser. Nothing is uploaded. The app only reads voicemails while it's your phone app (Android grants
  the voicemail permission to the default phone app only).
- **Send feedback adds nothing about you.** The email opens in your own email app; the app version, phone model and
  Android version go in only if you tick the box, and you see exactly what's added first.
- **Reactions, mute, quick replies, sounds, call notes and emergency contacts** are worked out and kept on the phone
  (emergency contacts are a contact group, so they sync wherever your contacts already do).

## What it can't protect against

- Someone who has your unlocked phone, or a phone that's rooted or has malware with full access.
- What happens to data after you send it somewhere yourself (a file you share, an account you add).
- Your Plenty Connect server can read the household's data (that's how its web page shows it). It's encrypted on
  the server's disk, so a copied disk or backup can't be read without its key. See plenty-connect's SECURITY.md.

Plenty Talk, Phone, Messages and Contacts are built from this one codebase.

## Reporting a problem

Found a way to get at someone's data, or anything else that weakens the promises below? Please tell us privately
first: open a [security advisory](https://github.com/plentysoftware/plenty-talk/security/advisories/new) on this repo
(only the maintainers can see it). Say what you found and how to repeat it. You'll get an answer within a week,
and credit in the release notes if you'd like it.

Please don't open a public issue for security problems until they're fixed.
