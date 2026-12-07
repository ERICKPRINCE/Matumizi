# Matumizi

An Android app that tracks your M-Pesa spending in real time. When M-Pesa confirms a payment, a
pop-up appears at the top of your screen asking what it was for. You type the reason right there in
the notification, without opening the app.

```
 ┌──────────────────────────────────────────┐
 │ ▪ Paid Ksh 250 to Naivas Prestige        │
 │   What was it for? Reply here.           │
 │   Fee Ksh 0 · Balance Ksh 984.56         │
 │   Ksh 136 left today                     │
 │  [ Add reason ]  [ Food ]  [ Transport ] │
 └──────────────────────────────────────────┘
```

* **Add reason** opens Android's inline reply box. Type, send, done.
* **"Ksh 136 left today"** (with a monthly budget set) is what is left of today's allowance after this
  payment, so you see the effect of a payment as it happens. It reads "Ksh 44 over today's share" or
  "Ksh 500 over this month's budget" when you are past the line. Switch it off in Settings > The pop-up.
* The two buttons next to it are your usual reasons for that payee, so most payments are one tap.
* After you give the same reason for the same payee twice in a row, later payments to them are filled
  in for you (a quiet notification with a "Change reason" button).
* Everything stays on your phone. There is no account and no internet access.

## Install

You need **Android Studio Rabbit 2 (2026.2.2) or newer** and your phone. The project uses Android Gradle
Plugin 9.5. Rabbit 2 is the first Android Studio release whose supported range reaches 9.5 (Rabbit 1 and
Quail stop at 9.4 or lower), so update first (Help > Check for Updates).

**Before you install the upgraded build over your current one, open Settings in the app and tap Backup once.**
Your data does not change shape in this upgrade and Room has never needed a version bump for a library update,
but this is your real money history and the build cannot be test-run on my side. A backup file takes seconds
and makes the worst case a restore.

1. **Open** this folder in Android Studio (File > Open). Let Gradle sync. The first sync downloads
   Gradle 9.6.1 and the libraries, so it needs internet and a few minutes.
   * If Studio offers to install **Android SDK Platform 37.1** or **SDK Build-Tools 36.0.0**, accept. The
     current Compose libraries are built against that platform. You can also tick it yourself in
     Tools > SDK Manager > SDK Platforms.
   * A yellow note saying compileSdk 37.1 is newer than the Android Gradle Plugin was tested with is a
     warning, not an error. Leave it.
   * If Studio offers to upgrade the Android Gradle Plugin to a preview version, ignore it.
   * If Gradle complains about the Java version, set File > Settings > Build, Execution, Deployment >
     Build Tools > Gradle > Gradle JDK to the bundled JDK (17 or newer).
2. On your phone turn on Developer options and USB debugging (or Wireless debugging) and connect it.
3. Pick the phone in the device list and press **Run**.

Without Android Studio: with JDK 17 or newer and the Android SDK (platform 37.1, build-tools 36.0.0)
installed, run `./gradlew assembleDebug` and install `app/build/outputs/apk/debug/app-debug.apk` on the phone.

### Tool versions

Changed on 30 Nov 2026 so that the new Compose animation features can be built. No app code changed in
that step.

| | Before | Now |
| --- | --- | --- |
| Android Gradle Plugin | 8.7.3 | 9.5.0 (Kotlin is built in; there is no separate Kotlin plugin) |
| Gradle | 8.9 | 9.6.1 |
| Kotlin | 2.0.21 | 2.4.21 |
| KSP | 2.0.21-1.0.28 | 2.3.12 |
| Room | 2.6.1 | 2.8.5 |
| Compose BOM | 2024.10.01 | 2026.11.01 (Compose 1.13, Material 3 1.5.0) |
| compileSdk | 35 | 37.1 (minSdk stays 26, targetSdk stays 35) |

The reason for each number, and the official page it came from, is in [docs/MOTION_PLAN.md](docs/MOTION_PLAN.md).
If a sync or a build fails, the first red line in Android Studio's Build tab is what to send.

## First run (about two minutes)

1. Allow **SMS** and **Notifications** when asked. Both are needed: SMS to hear the M-Pesa message,
   notifications to pop up the question.
2. If Android refuses the SMS permission and the option is greyed out, the APK was installed from a
   file rather than from Android Studio. Open Settings > Apps > Matumizi, tap the three dots at the top
   right, choose **Allow restricted settings**, then allow SMS again.
3. Stop Samsung from putting the app to sleep, or texts will be missed when the phone is idle:
   Settings > Apps > Matumizi > Battery > **Unrestricted**, and in Settings > Battery > Background
   usage limits turn off "Put unused apps to sleep" or add Matumizi to **Never sleeping apps**.
4. In Matumizi open **Settings > Send a test payment**. A pop-up for a made-up Ksh 150 payment should
   appear. Try the reply box. Test payments are never counted in your spending. If you have set a
   monthly budget, the test pop-up also shows the "left today" line as it would look for a real Ksh 150
   payment.
5. If the pop-up arrives silently in the notification shade instead of dropping down: press and hold
   it > Settings > **Reason requests** and set it to alert and pop up on screen.
6. Optional: Settings > **Import** (last 7, 30, 90 days or everything) to bring in M-Pesa texts that
   arrived before you installed the app. Imported payments are not asked about; open one from Home to
   add a reason.

## How payments are counted

| Message | Counted as spending? |
| --- | --- |
| Sent to a person, till payment, paybill, airtime, agent withdrawal | Yes, plus the transaction fee |
| Payment made from your Pochi / business balance | Yes, plus its fee (these texts show no M-PESA balance) |
| Card payment through M-PESA Card (Netflix, Google One...) | Yes, listed under the merchant's name |
| Reversal, or a card refund ("received from M-PESA GlobalPay") | Yes, as money back (reduces spending) |
| Fuliza repayment | No (the original payment was already counted) |
| Move between your own pots (M-PESA, Pochi, Business) | No |
| Money received | No, shown as "Money in" |
| Cash you hand to an agent to deposit ("Give Ksh... cash to ...") | No, shown as "Money in" |
| Balance checks ("Your account balance was ...") | Ignored, no money moves |

Fuliza's access fee (1% of each Fuliza amount) is not counted, so spending can be a few shillings low
for payments that Fuliza topped up.

Any payment can be switched on or off from its editor. A message the parser does not fully recognise
is still saved as "Other payment" as long as it starts with a 10-character receipt code and "Confirmed"
and contains a Ksh amount, so nothing you paid is silently dropped. The original text of each message
is kept in the app's database. If the same text arrives twice, the second copy is ignored (the receipt
code is unique).

## Screens

* **Home** answers one question first: how much can I still spend today?
  * A ring shows what is left of today's allowance, with the amount in the middle. The allowance is
    your monthly budget minus what you spent before today, divided by the days left in the month
    (today included), rounded down to a whole shilling. It is worked out once per day, so spending today
    uses it up instead of moving it.
  * A pill under the ring says where you stand: on track (with the daily amount that reaches the end
    of the month), over today's share (with the lower daily amount from tomorrow that keeps you inside
    the month), or budget used up.
  * A week card shows the last 7 days as bars with your plan per day as a line.
  * Below that: the period chips (Today, 7 days, This month, All time), a banner when payments still
    need a reason, the search box, and payments grouped by day. A payment without a reason says
    "Add a reason" in orange, so gaps are easy to spot. **+** adds cash spending.
  * The ring needs a monthly budget (Settings). Without one, Home shows what you spent today and a
    **Set** button that opens Settings.
  * **Tap the ring** and it turns over to a card that shows how the number adds up: what was left of the
    month's budget when today began, shared over the days left, minus what you have spent today. The last
    line is exactly what the ring said. Tap it again to turn it back. (With no budget there is no sum, so
    it does not turn.)
  * **Scroll down** and the ring tucks into a slim bar at the top (a small ring, what is left today, and a
    little week chart). Its second line follows the day you are scrolled to, and you can drag a finger across
    the little bars, or tap one, to jump to that day.
  * **Pull down** at the top of the list to look for new payments straight away.
  * **When a payment arrives** while Home is open, its row drops in at the top of today, the digits in the
    ring roll to the new amount, the arc eases to its new length, today's bar springs, and you feel a light
    tap. A payment that takes today past 75% of its share gets a clearer tap of its own, and one that takes it
    past all of it a firm press.
  * The first time you see the ring over today's share (or over the month) on any day, its edge ripples for a
    few seconds and then stands still; coming back to Home or scrolling the ring back into view does not start
    it again.
  * Tapping a payment grows the editor out of its row; the add button grows it out of the button.
  * The search box finds payments by payee, reason, category, receipt code or amount, within the chosen
    period (pick All time to search everything) and shows how many it found and what they came to.
* **Insights** opens with a dark green card, **"in your words"**: the reasons you typed for the chosen
  period, each as a word sized by how much it came to (a big "Rent" next to a small "Airtime"), with
  the amount beside it (Ksh 7.9k, Ksh 430). It follows the period chips. If some payments still have
  no reason, a line under the words says how much. Below it: the last 14 days (always 14, whatever the
  period), spending by category, and what you spent on most (grouped by reason, or by payee when there
  is no reason). Matatu tills named after a number plate ("Nicco Movers - KDV 119X") are counted as one
  payee per SACCO, and a reason you give for one vehicle is remembered for all. The 14-day chart has a
  spoken summary for TalkBack, one line per day.
* **Settings**: permissions, the pop-up (auto-fill, money received, "left today"), who to listen to,
  look (wallpaper colours), **vibration** (whether your phone lets the small taps through, and a button to try
  them), monthly budget, import (with a progress bar; "Everything" asks first),
  **Backup** (back up now, restore), export to CSV, test.
* **Deleting a payment** happens at once and shows "Payment deleted" at the bottom with **Undo** for
  a few seconds.
* **Motion and accessibility.** Everything that moves is brief and tied to something you did or something
  that happened; nothing on Home moves by itself once it has settled. With Android's own **Remove
  animations** switched on (Settings > Accessibility), the motion is left out: things swap at once, with no
  tint, roll, wave or turn. Only what your finger drives still follows it (the pull, the scrub, the back
  swipe, the ring tucking away as you scroll). The taps follow the phone's touch-vibration setting (if you feel none, Settings > Vibration says why). For
  TalkBack, the ring, the pinned bar and the week card each read as one sentence, the ring is a button that
  turns over to read out the sum, each day's name is a real heading, and a payment says what a tap does.
  Two touches are best on Android 13 or later: the frosted edge under the pinned bar is left out on older
  phones (the bar stays solid), and the ring's glow, which is a smooth shader on Android 13 and later, is
  built from a few faint wider arcs before that.
* **Look.** The app uses its own green and cream palette in light and dark mode. If you would rather
  it follow your phone's wallpaper colours, turn on Settings > Look > "Use my wallpaper colours"
  (Android 12 and later). No custom font is bundled; the app uses the phone's own, with a serif in the
  "in your words" card and tabular figures so amounts line up.

## Backing up and restoring

Your reasons exist only on the phone, so a lost, reset or replaced phone would lose them. The M-Pesa
texts themselves are not the problem (the amounts can be read again from the inbox), but the reasons
you typed cannot be recovered from anywhere else.

* **Settings > Backup > Back up now** writes one file (`matumizi-backup-<date>.json`) to a place you
  choose in Android's own file picker: Downloads, Google Drive, a USB drive. Matumizi needs no storage
  permission for this and never uploads anything itself. The file holds every payment (except the
  made-up test ones), the reason and category you gave, the "counts as spending" switch, the payee
  memory behind auto-fill, the monthly budget and the sender list. It also holds the text of each
  M-Pesa message, so **treat it as private**: it is plain text and anyone who opens it can read it.
* Before writing, the app checks that its own restore code can read the backup it has just built, so
  it does not hand you a file that could not be restored. (It does not re-open the saved file from
  wherever you put it, so if you move it around, a restore on the new phone is the real test.)
* **Restore** picks a backup file and only **adds**. A payment that is already on the phone (matched by
  its receipt code) is left exactly as it is, apart from one case: if the phone's copy has no reason,
  no category and the default counting, and the backup has them, they are filled in. Reasons you typed
  or changed on this phone are never overwritten, and test payments are never restored. Payee memories
  are taken from the backup only when the phone has none or the backup's is newer; the budget and
  senders are only filled in when the phone still has the defaults.
  So restoring onto a new phone is: install, allow SMS, Settings > Restore, pick the file.
* Restoring the same file twice changes nothing the second time. A file that is not a Matumizi backup,
  or was made by a newer version of the app, is refused with a plain message and nothing is changed.
  Rows in a file that cannot be read are skipped and counted in the message.
* **Home** shows a "Keep your reasons safe" card once you have typed 10 or more reasons and there is no
  backup, or the last one is over 30 days old. **Not now** hides it for a week.
* Android's own automatic backup stays **off** on purpose (see Privacy), so this file is the only way
  to move your reasons.

## Missed texts

When the app comes to the front it quietly looks through the inbox again for M-Pesa texts it never
saw, for example because Samsung had put Matumizi to sleep when they arrived. It starts a day before
the newest payment that came from a text (never more than 60 days back), skips anything already saved
by receipt code, runs at most every 5 minutes, and only if the app may read texts and has saved a
payment from a text before. It says "Caught up on 2 missed payments" only when it found something.
Caught-up payments are not asked about, like imported ones; open one from Home to add a reason.

## What has been checked, and what has not

* The message parser, categories, totals, auto-fill rules, sender filter and ask rules are plain Kotlin
  with **274 unit tests** (`app/src/test`, run with `./gradlew test`). That includes the daily
  allowance maths on Home, the word sizing and amount shortening on Insights, the reason totals, the
  JSON reader and writer behind backups, backup and restore (including restoring twice, restoring
  over changed payments, damaged files, and files from a newer version), the catch-up timing, the
  backup reminder and the "left today" wording. Since the motion work it also covers the arithmetic
  behind each animation: how far the ring has tucked away, which day the list is showing, which bar a
  finger is over, the digit roll, the first-open entrance, the turn of the ring, and the sum on its back
  (which has to add up to the ring's number to the shilling).
* The parser and totals were replayed against a full year of your real M-Pesa texts (2,728 messages,
  Dec 2025 to Nov 2026, from the SMS Exporter app):
  * Every message is either a payment or a recognised non-payment (failed attempts, Fuliza notices,
    balance checks). No payment-looking text is left as "unknown".
  * For about 1,400 payments, the balance printed in the text equals the previous balance minus the
    parsed amount and fee, to the cent. About 480 more payments that Fuliza topped up match the Fuliza
    amount in their notice. The few dozen that do not line up are mostly Fuliza auto-repayments that the
    texts show in a different order (or not at all), plus a few texts missing from the export.
  * 8 to 21 Nov 2026 comes to Ksh 6,268 spent and Ksh 200 received, the same as your M-Pesa statement
    for those days.
* The Android code (receiver, notification, database, screens) could **not be compiled where this was
  written** because there was no Android SDK. The pure-Kotlin core compiles cleanly; the screens were
  parsed and reviewed by hand, but the compiler could not check them against the Compose libraries.
  Up to 29 Nov the app was built and run on your phone: the "left today" line was seen in the pop-up, and
  you confirmed that the features of that round (backup and restore, the Home reminder, the catch-up scan)
  work as intended. On 30 Nov the upgraded tools built and passed the unit tests on your machine, after one
  wrong import was removed.
  **The motion work that came after that (1 to 4 Dec) was not compiled where it was written, and no result
  from a build on your side has come back yet.** It was checked here by syntax scans, by matching every new
  import against the libraries' reference pages, and by the unit tests of its arithmetic, none of which can
  replace a real build. Newer Kotlin rejects some mistakes that the one used here lets through, so expect that
  the first build may name a line to fix. Send the first red error and it will be fixed; the earlier zips
  split the work by stage so a failure can be pinned down. After it builds,
  [docs/DEVICE_CHECKLIST.md](docs/DEVICE_CHECKLIST.md) starts with five things to try, then goes stage by stage.
* The "left today" line is set as the notification's header text. On your Samsung it shows in the
  notification shade both collapsed (beside the title) and expanded (beside the app name), which is
  where it was seen working. The banner that drops down at the moment a payment arrives has not been
  looked at. If the line is missing there, say so and it can move into the visible text.
* A **"balance does not add up" alert** was tried on paper and not built. The idea: each text prints
  your M-Pesa balance, so if the balance falls by more than the payment and its fee, a text must have
  been missed. Against your year of texts, about 2,000 consecutive pairs could be checked. 98% followed
  exactly, or ended at zero because Fuliza covered the difference. The other 38 (about 1 payment in 50)
  did not, and the texts alone do not say why: some mix in a different balance (Pochi or business),
  some are Fuliza repayments, some are texts that arrive out of order, and some have no visible cause.
  For 8 to 21 Nov, the one stretch with a statement to check against, nothing was missing, yet the check
  found five mismatches. An alert that is wrong that often teaches you to ignore it, and the catch-up
  scan already covers the most common real cause: a text that arrived while the app was asleep.
* The new Home and Insights looks were drawn as mock-ups first, with invented sample amounts. They have
  been seen running on a phone (light mode, with a handwriting system font) but not in dark mode.
* The app uses whatever font your phone is set to, and on Samsung phones a custom system font replaces
  every font family, including the serif meant for the "in your words" card. Only a font bundled inside
  the app is immune to that.
* M-Pesa wording varies for less common transactions (Small Business, M-Shwari, KCB and similar).
  Pochi, Business, agent deposits, card refunds and balance checks are covered because they appear in
  your own texts. If a real message is read wrongly, the "Last text Matumizi saw" box in Settings shows
  what happened to it, and the parser is easy to adjust given the text.

## Where things are

```
app/src/main/java/app/matumizi/
  core/      message parser, categories, totals, rules,     (plain Kotlin, unit tested)
             safe-to-spend maths, word sizing, "left today" line,
             backup file (Json, Backup, Restore), catch-up timing,
             the arithmetic behind each animation (ring collapse, scroll-spy,
             scrub, digit roll, entrance, flip, the sum behind the ring)
  data/      Room database, settings, Capture (save + ask), inbox import,
             BackupMapping (database rows <-> backup rows)
  sms/       SmsReceiver: runs when any text arrives
  notify/    Notifier: the pop-up and reply box; ReplyReceiver: gets what you type
  ui/        Compose screens: Home (HomeScreen, HomeDock, HomeWeek), Insights, Settings, the editor
             (EditorHost, EditorForm), theme, and the motion pieces: Motion (timings and the "Remove
             animations" check), Haptics (the small taps), EntranceClock, RollingText, RingGlow, RingWave, RingWhy,
             Frost
app/schemas/ the database layout, written by Room on every build. Keep it in version control.
docs/        MOTION_PLAN.md: every animation idea, how it is built, in what order, and why
             DEVICE_CHECKLIST.md: what to try on the phone, stage by stage
```

### Changing the database safely

Every saved reason lives in one Room database, currently **version 1**, and there is deliberately no
`fallbackToDestructiveMigration()`: if the layout ever changes without a migration, the app should fail
loudly rather than quietly erase everything. To change what is stored:

1. Build once on the current code, so Room writes `app/schemas/app.matumizi.data.AppDb/1.json`. Keep
   that file. It is the record of the layout every installed phone has.
2. Raise `version` in `data/AppDb.kt` and add a `Migration(1, 2)` to `AppDb.MIGRATIONS` that alters the
   tables without deleting rows (for example `ALTER TABLE tx ADD COLUMN ...`).
3. Build again; Room writes `2.json`. Keep it too.
4. Back up on a phone with real data first, install the new build over the old one, and check that
   every payment and reason is still there.

Backup files carry their own format number, separate from the database version, so a backup made today
can still be restored after the database changes.

## Motion plan

On 29 Nov you approved every animation idea from the Home-screen brainstorm, together with the tool
upgrades they need. All eight are now written: the ring that tucks into a pinned bar as you scroll, the chart
and list that move each other, pulling the ring to look for new payments, the drain when a payment arrives,
the row that grows into its editor, the wavy ring when you are over today's share, the frosted bar with the
ring's glow, and the small extras (the ring that turns over, tabs that fade through, banners that slide, the
first-open entrance). The saved list, the rules every animation follows, the build order, what the final audit
found and the sources are in [docs/MOTION_PLAN.md](docs/MOTION_PLAN.md). Each piece is marked there as built
(written and checked here) and ticked again once you have run it on your phone; none has been ticked yet.
What to try on the phone is in [docs/DEVICE_CHECKLIST.md](docs/DEVICE_CHECKLIST.md).

## Privacy

Matumizi only reads texts from the senders listed in Settings (default `MPESA, M-PESA`) and only
stores the ones that look like M-Pesa payment confirmations. Other texts are ignored the moment they
arrive. Data lives in the app's private storage and is excluded from Android's automatic backups, so
it leaves the phone only when you choose: **Export to CSV** or **Back up now**, each to a place you
pick. A backup file includes the text of each saved M-Pesa message, so keep it somewhere only you can
open.
