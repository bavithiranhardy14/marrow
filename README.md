# MORROW

A private, offline Android habit tracker. No login, internet permission,
ads, analytics, backend, Azure, or cloud backup. MIT licensed.

## Install

**[Download the latest APK — MORROW 1.9](https://github.com/bavithiranhardy14/marrow/raw/refs/heads/int/apk/MORROW-1.9.apk)**

The download is the release-signed APK. Open it on Android 8.0
or newer to install. Android may ask you
to allow installation from the app used to open the APK. No account needed.
Allow notifications if you want the default 9 PM reminder.
When updating, install over the existing app without uninstalling to keep
your habits and diary.

Prefer to build it yourself? Follow **Build and verify** below to generate
`dist/MORROW-1.9.apk`.

## Use

- The main menu is a floating circle at the bottom-right, not a bottom bar.
  **Hold Menu**, drag toward Today, Diary, Insights or Settings, and **release**
  to open the highlighted screen. Release at the center or away from all
  choices to cancel. You can also tap Menu, then tap a labeled option;
  standard accessibility focus/click works on these buttons. Tap Close or
  press Back to dismiss the expanded menu.
- On first launch, enter your **name** (required). Optionally add a personal
  goal and date of birth; age is calculated automatically from the birth date
  and current date. No separate age entry is needed. Future birth dates are
  not accepted.
- Choose a reminder time (default 9 PM) and any starter habits, or start empty.
  During first-time profile setup, **Your color style > Choose color style**
  lets you preview and choose Barcelona, Manchester United, CSK or RCB.
  **Apply theme** updates your setup preview without losing profile fields;
  **Start my MORROW** saves the choice with your profile settings. Cancel
  keeps the previous choice, and CSK is preselected if you leave it unchanged.
  Tap **Start my MORROW**. All profile details stay local; this is not a login.
- Change your name, goal or birth date using **Settings > Edit profile**.
  Leave the birth date unset or clear it if you prefer not to store it.
- Updating from 1.0 asks for a local profile without changing existing habits
  or entries. Install 1.9 over earlier versions **without uninstalling** to keep your data.
- Start with water, green vegetables, exercise, sleep, five-minute meditation,
  limit sugar, and antioxidant foods.
- Today uses a soft-colored **bento grid** with habit icons and progress rings.
  Completed tiles gain a checkmark and stay in place rather than jumping to a
  separate list. Narrow screens and larger text use a readable single column.
  Past dates show that day's progress.
- Tap a tile, **Add amount**, **Add details** or **Check in**, or long-press a tile
  and drag it onto **Drop here to check in**. Dragging opens an entry; it never
  invents progress. Completing a goal gives a subtle fade and haptic feedback.
- **Settings > Appearance > Choose color style** offers only four
  Barcelona-, Manchester United-, CSK- and RCB-inspired styles. Tap a
  palette for a live preview, then **Apply theme**. Cancel leaves your saved
  style unchanged. Backgrounds, tiles, forms, diary and the circular menu use
  your colors, which stay saved after reopening and transfer with your backup.
  RCB uses a deep red background, bright red actions and gold trim; Barcelona
  uses navy/burgundy with yellow accents; CSK uses clean white, yellow and blue;
  Manchester United uses white, red and black. Contrasting habit tiles, original
  corner stripes and a team label make the selected style easy to recognize.
  All pages, entry sheets, previews and the circular menu follow the selection.
  CSK is the default. The retired MORROW style migrates to CSK and Real Madrid
  migrates to Manchester United, including when restoring older backups.
  These are independent color inspirations, not official team products;
  no team logos or licensed jersey artwork are included.
- **Add habit** is available on Today and Settings. Give it a name and choose
  **Amount** (goal and unit), **Details** (food/activity notes) or **Done**
  (a simple check-in). Entry sheets include quick amount buttons and clearly
  labeled, rounded fields.
- Daily check-ins offer large quick-amount buttons, a **Use remaining** shortcut,
  and an **After saving** preview. Shortcuts only fill the amount; nothing is
  recorded until you tap **Save progress** or **Save entry**. The Save/Cancel
  actions stay below the scrollable form, including when the keyboard is open.
  Food/activity details remain required. **Previous entries** expands existing
  notes without taking space from the new entry; Cancel discards unsaved input.
- Add amounts incrementally: +1 liter toward a 2-liter goal remains in
  unfinished; the next liter completes it. Goals can be changed in Settings.
- Exercise accepts minutes plus an activity description. Food habits require
  what you consumed. Other habits allow optional notes. Each entry is retained
  in that day's notes. View full notes by opening the card.
- Use the date selector to inspect or correct past entries. The card's `...`
  menu can reset that day's entry so you can re-enter a corrected amount.
  Missed entries can also be added before installation or a habit's original
  start date: tap **<** or the date label on Today, select a past date, and log
  the habit. For example, on November 29 choose November 28 to record that
  night's sleep. The date picker supports dates from 1900 through today.
  Earlier entries use the habit's earliest saved goal; saving extends only
  that habit's tracking start to the entered date. Other habits' start dates
  and later goal changes stay unchanged. Cancel does not create history.
- **Insights** shows weekly/monthly completion, individual habits and daily
  totals. Tap a day to read its quantities and notes. Weeks start Monday;
  future days and days before each habit's tracking start do not enter the
  denominator. Backfilling extends that habit's tracked period, so intervening
  days without entries count as missed days.
- **Settings** lets you create habits, rename them, change targets, archive
  them and configure reminder time. Changes apply from today; older goals
  and records remain unchanged. Tracking type is fixed after creation.
  Units are also fixed to avoid relabeling existing amounts.
- **Settings > Build MORROW with us.** links to the
  [GitHub repository](https://github.com/bavithiranhardy14/marrow) to browse
  source or give a star, and to [create an issue or suggest a feature](https://github.com/bavithiranhardy14/marrow/issues/new).
  These open externally in your browser; MORROW still has no internet permission.
  GitHub requires an account to star or post. Never attach private diary text
  or personal backups to public issues.
- Starter targets (including 2 liters of water, 30 exercise minutes and 8
  sleep hours) are editable examples, **not medical recommendations**.
- **Diary** is a dated, lined notebook for daily writing. It autosaves after
  a short pause and when you leave the page; **Save diary** explicitly saves
  too. Previous pages can be opened from the list or date selector. Each day
  holds up to 100,000 characters. Save failures are displayed, not hidden.

Profile, habit and diary data are in the app's private SQLite database.
Automatic Android cloud and device-transfer backups remain disabled.
**Uninstalling or clearing storage deletes local data. Download a backup first.**

## Move to a new phone

1. On the old phone, choose **Settings > Download backup** and select a private
   file location. This saves a versioned JSON file with all profile fields,
   active/archived habits, historical goals, progress and notes, diary pages,
   theme, and reminder time/enabled settings.
2. Transfer that file yourself using USB, nearby sharing or a location you trust.
3. Install MORROW on the new phone. Choose **Already have a backup? Restore**
   on the welcome page, or **Settings > Restore backup**.
4. Pick the JSON file and confirm **Replace and restore**. Restoration replaces
   local data, never merges or duplicates it. Back up any local data you want
   to keep first. Invalid/truncated/unsupported files and inconsistent records
   are rejected; database replacement is transactional.
5. Allow notifications on the new phone if you want reminders. Notification
   permission is device-specific and is not transferred.

Backups are **not encrypted** and include personal information and diary text.
Keep them private. The app never uploads them automatically. Export/import
uses Android's system file picker without broad storage permissions.
Files are limited to 32 MB; an oversized file reports an error.
The JSON envelope has `format: "MORROW"`, `version: 1`, `exportedAt`, `tables`
and `reminder`, plus `appearance.theme` in newer backups. Older backups without
appearance restore successfully using the default CSK style.
Restore expects the complete MORROW-generated format, not
arbitrary JSON or a CSV file.

Reminders use inexact local Android alarms, not a server. Android battery
management may delay them. Notification permission is needed on Android 13+.
The app restores scheduling after reboot, time changes and app updates.
After a force-stop, reopen the app to restore reminders.

## Build and verify

Requires JDK 17+, Android SDK platform 36, and Gradle 9.1.0. Set `ANDROID_HOME`
to your Android SDK directory. A Gradle wrapper is included.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug
```

The debug APK is installable for development. The unsigned release APK needs
local signing with Android SDK `apksigner` before distribution. Keep signing
keys outside source control, and reuse the same key for future updates.
The distributable APK in `dist` is locally release-signed; its signing key
is not part of the source.

For a verified, signed release on Windows:

```powershell
.\build-apk.ps1
# With dependencies already cached:
.\build-apk.ps1 -Offline
```

This runs tests/lint and writes `dist/MORROW-1.9.apk`. It creates a private
signing key outside the workspace at `%USERPROFILE%\.morrow\signing`.
Its password is encrypted with Windows DPAPI for your current user.
Keep that directory and your Windows user profile for signing future updates;
never publish the key or password. To use another location, pass
`-SigningDirectory`. Build-tools 36.0.0 are required by this script.

The dependency download uses the Windows certificate store. The app itself
has no network capability. Runtime code uses only Android/Java APIs; JUnit
is a development-only test dependency.

Emulator/device smoke tests (use a **test device only**, as these reset
MORROW's test database):

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
adb install -r .\app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb shell am instrument -w org.morrow.habits.test/org.morrow.habits.SmokeInstrumentation
```

The smoke test requires Android 10+ and verifies SQLite persistence,
incremental amounts, food notes, historical goals, archive/reset, actual
drag-to-check-in input, completed cards and weekly/monthly summary results.
It also verifies local reminder delivery and suppression when disabled.
Profile tests cover required-name validation, optional fields, starter
selection, persistence, editing and preserving v1 history during migration.
Onboarding cases also cover choosing/previewing/canceling team colors, retaining
profile drafts across activity recreation, and saving the theme on submission.
Age tests cover birthday boundaries, leap-day births and future-date rejection.
Additional smoke cases cover custom habit creation from Today, diary saving
and date separation, complete backup round-trip, repeated replacement without
duplicates, and invalid/truncated/orphan-record rejection with rollback.
Menu tests exercise real hold/drag/highlight/release navigation, center-release
cancellation and the tap-based fallback.
Entry cases verify amount shortcuts and previews do not save early, invalid
amounts and missing required details cannot be saved, and Cancel discards input.
They also open the real keyboard and verify Save stays above it.
Theme tests cover live preview, Cancel/Apply, persistence after reopening,
diary/menu colors, theme backup round-trip, legacy backups and invalid-theme
rejection. Palette tests enforce at least 4.5:1 text contrast. Bento tests
verify two-column layout and stable tile positions after completion.
GitHub link cases verify external URLs, no personal-data extras, and an explicit
error when a browser is unavailable.
Backfill cases cover yesterday's sleep on installation day, Cancel, older
dates through the date picker, unchanged today's entries, historical goals,
unaffected other habits' tracking dates, rejected amounts and backup restore.
