# Household check: org.plentysoftware.contacts.debug

## Problems

None found.
Screen: normal, 1080x2400


## Plenty Connect app first


![Plenty Connect app: joined](shots/001-plenty-connect-app-joined.png)  
Plenty Connect app: joined

- the Plenty Connect app joined the test household


## light


![light: first open 1](shots/002-light-first-open-1.png)  
light: first open 1

![light: first open 2](shots/003-light-first-open-2.png)  
light: first open 2

![light: first open 3](shots/004-light-first-open-3.png)  
light: first open 3

![light: main screen](shots/005-light-main-screen.png)  
light: main screen

![light: main screen: Pin](shots/006-light-main-screen-pin.png)  
light: main screen: Pin

- light: main screen: opened Pin

![light: tab New contact](shots/007-light-tab-new-contact.png)  
light: tab New contact

![light: settings](shots/008-light-settings.png)  
light: settings

![Settings > Plenty Connect](shots/009-settings-plenty-connect.png)  
Settings > Plenty Connect

- Settings > Plenty Connect: opened a new screen or dialog

![Settings > Sharing contact groups](shots/010-settings-sharing-contact-groups.png)  
Settings > Sharing contact groups

- Settings > Sharing contact groups: opened a new screen or dialog

![Settings > Accounts and sync](shots/011-settings-accounts-and-sync.png)  
Settings > Accounts and sync

- Settings > Accounts and sync: opened a new screen or dialog

![Settings > Tabs](shots/012-settings-tabs.png)  
Settings > Tabs

- Settings > Tabs: opened a new screen or dialog

![Settings > Contacts](shots/013-settings-contacts.png)  
Settings > Contacts

- Settings > Contacts: opened a new screen or dialog

![Settings > Blocking](shots/014-settings-blocking.png)  
Settings > Blocking

- Settings > Blocking: opened a new screen or dialog

![Settings > Make it yours](shots/015-settings-make-it-yours.png)  
Settings > Make it yours

- Settings > Make it yours: opened a new screen or dialog

![Settings > Accessibility](shots/016-settings-accessibility.png)  
Settings > Accessibility

- Settings > Accessibility: opened a new screen or dialog

![Settings > Language and region](shots/017-settings-language-and-region.png)  
Settings > Language and region

- Settings > Language and region: opened a new screen or dialog

![Settings > Notifications](shots/018-settings-notifications.png)  
Settings > Notifications

- Settings > Notifications: opened a new screen or dialog

![Settings > Set as default](shots/019-settings-set-as-default.png)  
Settings > Set as default

- Settings > Set as default: opened a new screen or dialog

![Settings > About Set as default](shots/020-settings-about-set-as-default.png)  
Settings > About Set as default

- Settings > About Set as default: opened a new screen or dialog

- Settings > App permissions: opened another app (com.android.settings)

![Settings > About App permissions](shots/021-settings-about-app-permissions.png)  
Settings > About App permissions

- Settings > About App permissions: opened a new screen or dialog

![Settings > Your data](shots/022-settings-your-data.png)  
Settings > Your data

- Settings > Your data: opened a new screen or dialog

![Settings > Backups](shots/023-settings-backups.png)  
Settings > Backups

- Settings > Backups: opened a new screen or dialog

![Settings > Recycle bin](shots/024-settings-recycle-bin.png)  
Settings > Recycle bin

- Settings > Recycle bin: opened a new screen or dialog

![Settings > About Recycle bin](shots/025-settings-about-recycle-bin.png)  
Settings > About Recycle bin

- Settings > About Recycle bin: opened a new screen or dialog

![Settings > Privacy and security](shots/026-settings-privacy-and-security.png)  
Settings > Privacy and security

- Settings > Privacy and security: opened a new screen or dialog

![Settings > Advanced](shots/027-settings-advanced.png)  
Settings > Advanced

- Settings > Advanced: opened a new screen or dialog

- Settings > Help: opened another app (com.android.chrome)

![Settings > About](shots/028-settings-about.png)  
Settings > About

- Settings > About: opened a new screen or dialog


## Scenarios (checked on the server)


- first install, after the Plenty Connect app: {"devices": [["Old Pixel", "dev_lvYsfLTf.", "removed", null], ["Work phone", "dev_iiwdewG-.", "on", null], ["Google sdk_gphone64_x86_64", "dev_uG3NxiDA.", "on", null]], "records": {"contacts": {"dev_3ewOC2_z.": 1, "dev__1BmuHu3.": 1, "dev_iiwdewG-.": 1, "dev_uG3NxiDA.": 1}}}

![reinstalled: first open 1](shots/029-reinstalled-first-open-1.png)  
reinstalled: first open 1

![reinstalled: first open 2](shots/030-reinstalled-first-open-2.png)  
reinstalled: first open 2

![reinstalled: first open 3](shots/031-reinstalled-first-open-3.png)  
reinstalled: first open 3

![reinstalled: after Use Plenty Connect](shots/032-reinstalled-after-use-plenty-connect.png)  
reinstalled: after Use Plenty Connect

- uninstalled and installed again: {"devices": [["Old Pixel", "dev_lvYsfLTf.", "removed", null], ["Work phone", "dev_iiwdewG-.", "on", null], ["Google sdk_gphone64_x86_64", "dev_uG3NxiDA.", "removed", "dev_lCP6oNbtgD4I"], ["Google sdk_gphone64_x86_64", "dev_lCP6oNbt.", "on", null]], "records": {"contacts": {"dev_3ewOC2_z.": 1, "dev__1BmuHu3.": 1, "dev_iiwdewG-.": 1, "dev_lCP6oNbt.": 1}}}

![reinstalled: main screen](shots/033-reinstalled-main-screen.png)  
reinstalled: main screen

![Plenty Connect page](shots/034-plenty-connect-page.png)  
Plenty Connect page

![left Plenty Connect](shots/035-left-plenty-connect.png)  
left Plenty Connect

- left and joined again: {"devices": [["Old Pixel", "dev_lvYsfLTf.", "removed", null], ["Work phone", "dev_iiwdewG-.", "on", null], ["Google sdk_gphone64_x86_64", "dev_uG3NxiDA.", "removed", "dev_lCP6oNbtgD4I"], ["Google sdk_gphone64_x86_64", "dev_lCP6oNbt.", "on", null]], "records": {"contacts": {"dev_3ewOC2_z.": 1, "dev__1BmuHu3.": 1, "dev_iiwdewG-.": 1, "dev_lCP6oNbt.": 1}}}
# The test household

- Declan (admin): the app on the emulator joins as him.
- Sam: shares a calendar (Sam's footy), a note (Holiday ideas) and a list (Camping gear) with Declan, can edit;
  keeps a diary note and a text to himself (Declan must not see them).
- The household: Family calendar (with Dinner at Nan's), School terms (a calendar link, from the server),
  Groceries list, a Wi-Fi note (view only), Aunty May (a family contact), a library card in Wallet.
- Declan's old phone (removed from the server): one of each thing for every app, "From your old phone (…)". They must come back.
- Declan's work phone (still on the server): one of each, "From your other phone (…)". They stay that phone's.
- Recordings (with their audio): one from the old phone, one from the work phone, and "Sam's voice memo" shared with Declan, view only.
- Recipes: a meal on the plan with each recipe. Warranty: a warranty. Plants: a home with a plant in it. Files: Declan's settings with two clouds, from the old phone.
- Talk: a contact, a call and a text from each phone (and the same for Contacts, Phone and Messages on their own).

## Server log
```
plenty-connect: not set up yet. Open the web page and use this setup code: TEST-HOUS-EHLD
Plenty Connect 0.16.0 on port 8787, data in /tmp/household-Sco1sm
```
