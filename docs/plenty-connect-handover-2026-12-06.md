# For the Plenty Connect chat: from the Talk chat (6 December 2026)

Talk, Phone, Messages and Contacts 0.9.0. Declan asked the Talk chat to do as much as possible itself, including
the app side of the shared code, and to leave only server work here. So this list has two parts: (1) a shared-code
branch to merge, which also covers what several other app chats asked for, and (2) server work.

## 1. Merge `plentysoftware/plenty-apps` branch `talk-0.9` into main

Talk 0.9.0 is built on this branch, which starts from main at `a9da2a6`. It's only app-side (settings screens and
Your data); there's nothing on the server. Once it's merged, every app gets it the next time it moves its shared code
to the newest main. Talk then moves its submodule from the branch to main.

What it changes, for every app:

- **Main settings page (`SharedPages.main`)**:
  - **Plenty Connect is the first section**, at the top. Gallery, Clock, Weather, Warranty and Recipes asked for
    this too.
  - **Notifications** can be one row opening the app's own page: the new `notificationsPage` parameter, with the page
    built by `SharedPages.notifications(context, id, description, sections)`, which adds Android's notification
    settings at the end. Apps that don't pass it look the same as before.
  - **Permissions** is a new section of its own, under Notifications and never inside it, as Declan decided in the
    Clock chat. It shows the new `permissionRows` (default apps, alarms...) and then "App permissions" (Android's page
    for the app). Every app gets the App permissions row.
  - **Send feedback** opens a choice:
    - "Email Plenty Software" (support@plentysoftware.org, no account needed). Before the email app opens, a tick box
      offers to add the app version, phone model and Android version. It's off by default, and the person sees
      exactly what would be added.
    - "Report on GitHub" (the app's `issuesUrl` + `/new`).
    
    Declan asked for this in every app.
- **Your data (`SharedPages.dataSections`, used by `yourData`)**:
  - **Export and import**: "Choose what to export" and "Choose what to import", with a tick box for:
    - each kind of the app's data (new and optional: `PlentyDataSource.parts`, plus `export(context, parts)` and
      `importFile(context, file, name, parts)`; apps without them get one tick box for all their data, as before);
    - Settings, which is now the settings file: ticking only Settings replaces the old "Save my settings to a file";
    - Plenty Connect details.
  - Importing an old plain-JSON settings file still works. "Choose what to import" spots it and brings it in.
  - **Move your data** sends everything: all the data, every setting and the Plenty Connect details. Its page opens
    with a plain warning that it's a full copy, and on the receiving phone every part comes back.
  - This covers Declan's held item, merging "Move your data" and "Your data" into one row with a better explanation
    (Backups stays its own row).
  - `moveSection` is still there (deprecated) and flattens to one section, so apps that haven't switched still build.
    Apps with their own Your data page should switch to `dataSections(context) + their own sections`.
- **Advanced** keeps only "What's stored" and "Reset all settings". The settings file has moved to Your data.

Other app chats that asked for the same and can drop their own copies: Gallery, Clock, Weather, Warranty, Recipes,
Notes, Wallet, Calculator ("Send direct" is still theirs to sort out) and Calendar.

Still open, both in the shared settings screen:
- **The search bar's hint text is hard to read in many Plenty apps** (Declan's report). It's not on the branch: it's
  in the search bar styling.
- **Tablets: the last rows of a settings page sit under Android's taskbar.** Taps on them land on the taskbar
  instead. The screen check's tablet runs show it in every app (for example "About App permissions: nothing
  happened"). `PlentySettingsScreen` needs the navigation-bar inset (the taskbar counts as one) as bottom padding on
  its list. This was already happening before 0.9.0 (it showed up as "Advanced" on main's earlier tablet run).

## 2. Server work (Declan's go first: these are proposals)

1. **Plenty-to-Plenty messages (the closest Talk can get to RCS).** Google keeps RCS inside Google Messages, so Talk
   can't use it. Between people on the same Plenty Connect server, Talk could send messages through the server
   instead, falling back to SMS for everyone else. What the server would need:
   - a mailbox per person (by account) that holds encrypted messages until each of that person's devices has
     fetched them;
   - full-quality photos and video, using the existing `uploadFile`/`downloadFile` for anything big;
   - typing, delivered and read signals, and reactions, as small messages;
   - end-to-end encryption between phones (each device publishes a public key on the server; the server only
     relays), so the household server can't read these messages, unlike the rest of its data;
   - a way to tell the phones to check now (they sync every 15 minutes, which is too slow for chat). That probably
     means a long-poll endpoint or UnifiedPush.

   This is a big piece of work. Discuss it with Declan before starting. Talk's side gets built after the server's.
2. **Call notes with calls.** Talk 0.9.0 lets you add a note to a call in your history. Notes are on the phone for
   now and go with Export everything (they're in the `plenty_call_extras` settings file). To follow calls to another
   phone, call records on the server need an optional `note` field (text, up to 1000 characters). Talk would send it
   with the call and take it back on restore.
3. **Emergency contacts** need nothing: they're a contact group called "Emergency contacts", so they travel with
   contacts and groups already.
4. **Carried over from earlier**: tidying the duplicate copies of contacts on the server (one per app). Talk now has
   Find duplicates on the phone, which merges into one and puts the others in the recycle bin. The server side is
   still for later.

## For Declan

- The Talk chat has already pushed the branch. Merging it (and the shared-code checks in plenty-apps' own CI) is
  the Plenty Connect chat's job.
- Nothing above blocks Talk 0.9.0: it's released on the branch's shared code.
