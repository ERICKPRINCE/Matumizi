# Matumizi motion plan

**Status: approved in full.** On Sun 29 Nov 2026 (19:42, Nairobi) you said: *"I like them all so we are gonna
apply them all and upgrade whatever tool that needs to be upgraded for them to work well. No shortcuts."*
This file is the saved list. Every idea below is going in, and every tool that has to change for them will change.

Progress marks: ☐ not built · ◐ built, not yet run on your phone · ☑ built and confirmed on your phone.

## 1. Ground rules (they apply to every idea)

These come from the sources at the end (Apple's motion guidelines, the Android performance guide, the
reduced-motion article), so each one is a rule, not a taste.

- **Purposeful, brief, cancellable.** Motion explains a change: money moved, you scrolled, this row became that
  editor. It is never decoration on something you do all day, and a tap during an animation always wins.
- **Respect "Remove animations".** Compose's own animations already follow it. Anything I time by hand (the digit
  roll, the first-open stagger, the wave, the glow) checks the system animator scale and turns itself off when it
  is 0. Motion that is driven by your finger (the ring shrinking as you scroll) stays, because your finger is the
  clock.
- **Nothing endless on Home.** A looping animation drains the battery and pulls the eye. The wavy ring waves for
  a few seconds and then settles.
- **No per-frame recomposition.** Values that change every frame (scroll offset, pull distance) are read inside
  `graphicsLayer { }`, `Modifier.offset { }` and `drawBehind { }` lambdas, and booleans derived from them go
  through `derivedStateOf`. This is the Compose performance guide's advice and the reason scrolling stays smooth.
- **Money is never wrong, even for a frame.** Animated numbers are a display layer. The data underneath is always
  the true amount, the digits always end on it, and TalkBack reads the final text, not the in-between digits.
- **TalkBack keeps working.** The pinned bar is one element that reads "Ksh 89 left today". The editor layer
  takes focus when it opens and gives it back to the row when it closes.
- **Feedback you can feel.** Visual change is paired with a haptic where it helps (never a haptic alone), and the
  haptics follow the phone's own "touch feedback" setting. They are silent when that is off or battery saver is on,
  so Settings has a Vibration card that says which, with a button to try the three taps.
- **Light and dark are both checked** for every piece.
- **Fallbacks are quiet.** A blur that fades along its height and a shader glow both need Android 13. On older phones
  the bar stays solid and the glow becomes a soft stack of arcs, never a broken screen. minSdk stays 26.

## 2. The ideas

What the Home screen does today, for comparison: the ring fills once with `animateFloatAsState` (the only authored
animation in the app), the list jumps when data changes, switching tabs is an instant swap, and the editor is a
`Dialog`.

### 2.1 The ring follows you down ◐
**You see:** scroll the list and the big "safe to spend" ring shrinks and rises until it becomes a slim bar pinned
at the top: a small ring and "Ksh 89 left today". Scroll back up and it grows back. It is tied to your finger, so it
never lags or jumps.
**How:** the first item's scroll offset becomes a 0..1 progress through a pure function in `core/` (unit-tested).
Size, fade and position are applied inside `graphicsLayer { }` and `offset { }` lambdas. The pinned bar switches on
through `derivedStateOf` when the progress passes a threshold. Reference: the collapsing header in the iOS Weather
clone article.
**Done when:** scrolling is smooth with 500+ rows, the bar is announced once by TalkBack, and nothing jumps when
the list is shorter than the screen.

### 2.2 The chart and the list talk to each other ◐
**You see:** the week card is a scrubber. As you scroll the list, the bar for the day at the top lights up. Drag a
finger across the bars and the list glides to that day, with a light tick as you cross each bar. Day headers stick
to the top and carry that day's total.
**How:** scroll-spy maps the item under the pinned bar to a day (pure function, tested). Dragging uses pointer input
(horizontal drags only, so a vertical swipe still scrolls) and `animateScrollToItem` (a suspend call on the list
state). The ticks use the light tap (`Haptics.segment`).
**Two changes from the first sketch, and why (1 Dec):**
- *The week card alone cannot be the scrubber.* It scrolls off the screen long before the list reaches an older day,
  so a lit bar on it would almost never be visible and a drag on it would end the moment the list moved. So the
  pinned bar also carries the week as seven small bars. It lights the same day and takes the same drag. The big
  card keeps working while it is on screen; both share one set of animated values so they always agree.
- *No native `stickyHeader`.* The pinned bar's second line shows the day the list is at, with its total, which is
  what a sticky day heading would have shown. It does not depend on how a sticky header treats the list's top
  padding (which I could not confirm from the docs), and it leaves the day headings as ordinary list items.
**Done when:** the lit bar always matches the day under the pinned bar, and a drag lands exactly on a day, never
between two. A day with no payments (or outside the chosen period) is skipped, and the list stays where it is.

### 2.3 Pull the ring to catch up ◐
**You see:** pull down on Home and the ring itself stretches with your pull. Let go past the threshold and it
sweeps while the inbox scan runs, then ends with "Caught up on 3" (or "Nothing new").
**How:** `PullToRefreshBox` with a custom `indicator`, driven by `PullToRefreshState.distanceFraction` (0..1). The
release runs the same catch-up scan as app open, forced (it ignores the 5-minute spacing).
**Done when:** a pull with no new texts says so, a pull with new texts imports them, and an interrupted pull
(released early) cancels cleanly.
**Built (1 Dec), not yet run on a phone:**
- `PullToRefreshBox` does not move its content (its indicator is an overlay), so the whole list is moved with
  `graphicsLayer { translationY }` from `Pull.stretch(distanceFraction)`, a rubber band that eases off as you pull
  further (pure function, unit-tested). The default spinner is replaced by an empty indicator.
- A hint in the gap the pull opens says "Pull to look for new payments", then "Let go to look", then "Looking for
  new payments..." while it runs (`Pull.hint` / `Pull.text`, tested).
- While it looks, a pale arc circles the ring (`RingSweep`). Under "Remove animations" there is no arc; the hint
  words say it is looking.
- Two taps: a clear one when the pull passes the threshold (`Haptics.pullArmed`), a light one on release
  (`Haptics.pullReleased`).
  Pulling back under the threshold and letting go does nothing.
- The scan is `MainViewModel.pullToCatchUp()`, forced, with a 12-second limit so a text provider that hangs can
  never leave the ring looking for ever. The result is a snackbar: "Caught up on 3", "Nothing new", "Nothing saved
  from your texts yet. Use Import in Settings to bring in older payments." or "Could not finish looking just now.
  Pull again in a moment." (a pull that could not look never claims to be caught up; tested).
- For anyone who cannot pull: the pinned bar and the ring both offer a "Look for new payments" accessibility
  action that runs the same scan.

### 2.4 The drain ◐
**You see:** a payment arrives while the app is open. The new row drops in at the top of today with a soft
highlight. The ring's arc drains toward the new remaining amount while the digits roll like an odometer, each digit
on its own and in the direction of the change. Today's bar in the week card springs to its new height. One light
tap. Changing the period chip (Today / Week / Month) rearranges the rows in place instead of jumping, and the
totals roll to their new values.
**How:** `Modifier.animateItem` on keyed list rows (the row keys already exist). The digit roll is a small
composable fed by a pure "which digits change and which way" function in `core/` (unit-tested). The arc uses a
spring. Reference: Coinbase's RollingNumber (per-digit roll, optional colour pulse, accessibility label).
**Done when:** a burst of three payments in a second ends on the correct total, the roll can be interrupted by the
next payment without a glitch, and "Remove animations" makes it a plain swap.
**Built (1 Dec), not yet run on a phone:**
- *Which rows count as arrivals* (`Arrivals.fresh`, tested): a row that was not in the list a moment ago and is
  less than two minutes old. That keeps a period change, a search or a backup restore from lighting up rows that
  were merely revealed. At most four rows light at once, so a bulk import is quiet.
- *The row:* the whole list uses `animateItem()` on keyed rows and day headings, so new rows drop in and the rest
  make room; a new row also gets a soft tint that fades out over about two seconds (`TxRow`, drawn in `drawBehind`
  so the fade never recomposes the row).
- *The digits* (`RollingText`, plan from `Roll.plan`, tested): only the digits that changed roll, right-most first,
  upwards when the amount went up and downwards when it went down, each in 360 ms. A new payment during a roll
  starts a fresh roll from where the last one was heading, so the final text is always the true amount. When the
  digit count drops the width changes at once (a known small simplification). The accessibility text is the final
  text, never the digits in motion.
- *The arc* eases to its new length by itself, because the ring's fraction is one shared animated value that the
  big ring, the mini ring and (through `WeekMotion`) today's bar all follow.
- *Haptics:* one light tap for an arrival (`Haptics.arrival`). If the payment took the day past 75% or 100% of
  today's share, that tap is replaced by the milestone tap (clear at 75%, firm at 100%; `DayMilestone.crossed`,
  tested), never both.
- *Period chips:* rows change place with `animateItem`, and the amounts roll.
- *Remove animations:* the roll becomes a plain swap, the tint is skipped, and the rows swap in place. The taps stay.

### 2.5 The row grows into its editor ◐
**You see:** tap a row and it expands into the editor, as one piece, from where your finger was. Swipe back (or use
the back gesture) and it folds back into the row, following your finger.
**How (as planned):** `SharedTransitionLayout` with `sharedBounds` (the container transform), plus predictive back. The
editor is rebuilt from a `Dialog` into a full-screen layer in the same layout, because the shared element docs say
transitions do not work through `Dialog` or `ModalBottomSheet`. Everything the editor does today (reason, category,
counted switch, notes) stays.
**Done when:** every editing path still works (including opening from a notification), and back always returns
to the row you came from.
**Built (2 Dec), not yet built or run by you:**
- *A different mechanism from the one planned, on purpose.* Reading the library's own pattern for lists, each row is
  wrapped in `AnimatedVisibility`, which hands the row's space back to the list while the editor is open (the list
  would jump). Rows in a lazy list are also recycled as it scrolls, so there is not always a row to grow from (the add
  button and a notification tap have none), and scrubbing a shared transition with the back gesture across two scopes
  is the least documented part. So the editor is a card in the same layout, run by one number (0 = the card sits on its
  origin, 1 = it fills the screen) that is only read while drawing. The result is the same container transform, with
  far fewer moving parts, and its arithmetic is unit tested (`core/Container.kt`).
- *Where it grows from:* Home reports where each payment's row is (`EditorOrigins`), asked for only at the moment the
  editor opens or closes, so nothing is watched while the list scrolls. A row half under the pinned bar starts from
  the part that shows. The add button reports its own place. A notification tap, or a row scrolled out of sight, grows
  from the middle of the screen at 90% size. On the way back it looks again, and if the row has gone (deleted) the card
  shrinks to where it last was.
- *The card:* its corners ease from 28dp to square, its colour comes in over the first quarter of the movement, the
  form fades in once the card is mostly grown (and fades out first on the way back) and the rest of the screen
  darkens a little behind it. The form is laid out once at full size and revealed through the growing card, so nothing
  re-lays out while it moves. It is covered until it has finished growing, so nothing invisible can be tapped.
- *Back:* the back gesture drags the card part of the way home; letting go past the point carries it on to the row, and
  letting go the other way springs it back open (`PredictiveBackHandler`, with `enableOnBackInvokedCallback` on in the
  manifest). The 3-button back simply closes it with the normal shrink.
- *The form* (`EditorForm`) keeps everything the old dialog did, in a full-screen layout: close, title and Save along
  the top; reason, suggestions, categories, "Count in my spending" and delete below. Saving, Undo and the cash-spending
  path are unchanged. It stays inside the status bar, the navigation bar and the keyboard. The cursor moves into the
  box only after the card has finished growing, and the keyboard goes first when the card starts to close.
- *Screen readers:* the card announces itself ("Edit payment" or "Add cash spending"); the screen behind it is hidden
  from TalkBack while it is up and cannot be touched.
- *Remove animations:* the card appears and disappears at once.
- *Known, small:* text typed in the editor is not kept if the phone is turned while it is open (same as the old
  dialog). A second back press during the quarter-second close leaves the app.

### 2.6 A wavy ring when you are over today's share ◐
**You see:** while you are within today's share the ring is calm. Once you pass it, the ring turns wavy for a few
seconds, then settles into a gentle wave that does not move.
**How:** Material 3 Expressive wavy progress (`CircularWavyProgressIndicator`, the determinate form with a
`progress` lambda, and `waveSpeed`). Animation stops after a few seconds. Replaced by a plain ring when "Remove
animations" is on.
**Done when:** it never loops on screen for more than a few seconds and still reads clearly in dark mode.
**Built (3 Dec), not yet built or run by you:**
- *The real Material component, not a copy.* Material 3 1.5 has the wavy indicators as stable APIs, so the ring uses
  `CircularWavyProgressIndicator` itself. It is drawn at the size Google designed it for and scaled up to the ring's
  208dp, with the stroke and gap divided by the scale, so the wave keeps its designed proportions and the line is as
  thick as the flat ring's 14dp. (`ui/RingWave.kt`)
- *Its own amplitude.* The library's default flattens the wave once progress reaches 95%, which is exactly where an
  over-budget ring sits (full). The app passes its own amplitude so the wave shows at 100%.
- *The timeline* is plain arithmetic, tested (`core/Wave.kt`, `WaveRun`): the wave rises over 0.6 s, travels for about
  4 s, then settles over 0.8 s to a gentle wave at half height that stands still. At the end `waveSpeed` goes to 0, so
  nothing is drawn on a timer any more.
- *Once a day.* It runs the first time you see the ring over today's share on any one day in an app session
  (`Motion.claimWave`). Switching tabs, scrolling the ring back into view and turning the phone show the still wave and
  never start it again.
- *Only when it means something.* Within today's share the ring is the plain ring. Under "Remove animations" it is the
  plain ring even when over. The ring's spoken description is the same as before, and the indicator's own semantics are
  hidden so TalkBack never reads a second, different number.

### 2.7 A frosted pinned bar, and a glow ◐
**You see:** rows blur progressively as they slide under the pinned bar instead of being cut off, like iOS. On the
ring, a soft glow whose colour follows the state (calm green, warning amber, over-budget red).
**How:** progressive blur from Compose 1.13 (`Modifier.blur { }` with `BlurRadiusSpec` / `BlurStop`), or Haze
(`hazeSource` + `hazeBlur` with `HazeProgressive.verticalGradient`) if the built-in version cannot do a backdrop. Real
blur on Android 12+, a translucent scrim below that. The glow is an AGSL `RuntimeShader` on Android 13+ and a soft
shadow below that.
**Done when:** the bar is legible over any row, the glow is invisible to TalkBack, and the shader costs nothing when
the ring is off screen.
**Built (3 Dec), not yet built or run by you:**
- *Built-in blur, no Haze.* The new `Modifier.blur { }` blurs the composable it is put on, not what is behind it, so it
  goes on the list: the rows themselves blur as they slide up under the bar, which is the effect that was asked for.
  The blur is strongest at the very top edge (16dp) and falls to nothing just under the bar; where it stops follows the
  bar's height (`core/Wave.kt`, `BarBlur`, tested). It is only added once the list has scrolled, so at the top nothing is
  blurred and no extra layer exists. (`ui/Frost.kt`)
- *Android 13 and later.* A blur that varies along its height needs Android 13 (a plain one needs 12). Below 13 the bar
  stays solid, as today. The bar is 78% opaque where the blur is on, so a trace of it shows through; taps on the bar
  still do not reach the rows under it.
- *The glow* (`ui/RingGlow.kt`): an AGSL shader on Android 13 and later, drawn behind the ring. It spreads about 22dp
  past the ring's edge and only along the arc, so it follows the progress and not the empty track; its maths is tested
  (`core/Wave.kt`, `Glow`), and I drew it as a picture to check the angles and the falloff. Below Android 13, or if the
  shader ever fails to compile, eight faint stacked arcs make a soft version of it. It takes the arc's colour (the main
  colour while calm, the warning colour when over), is invisible to TalkBack, and nothing in it runs on a timer: it is
  drawn from the ring's value only.
- *Fading with the ring.* The ring's layer fades each part on its own (`CompositingStrategy.ModulateAlpha`) instead of
  through an off-screen copy, which would have cut the glow off at the ring's box as the ring tucks into the bar.
- *Room for the glow.* The ring has 10dp more space above it, so the glow fades out before the pinned bar cuts it.

### 2.8 The cheap extras ◐
Five small ones, built together (4 Dec) and checked the same way as the earlier stages. None has been built or run by
you yet; the first-open entrance and the ring turning over are the two I am least sure of, so they lead the Stage 9
checklist.

- **Flip the ring** ◐: tap the ring and it turns over (`graphicsLayer` rotation about Y, 400 ms) to a card that answers
  "why this number?".
  *Built (4 Dec), not yet built or run by you:*
  - *What the card says.* The sum behind the number, one step to a line, ending on the answer under a thin rule. On
    track: what was left of the month's budget when today began, shared over the days left, minus what you have spent
    today, equals what is safe to spend. Over today's share: today's share, minus spent, equals the gap, with what is
    left for the month under it. Over the month: the budget, minus spent, equals the gap. With no monthly budget there
    is no sum, so the ring does not turn. (`core/WhyAmount.kt`)
  - *It adds up on screen.* Every line is rounded the way the ring rounds it (money still to spend down, money spent
    up), and the tests try grids of budgets, days and amounts to check that the lines shown always add up to the answer
    shown, to the shilling, and that the last line of an on-track sum is exactly what the ring says.
  - *A card, not a disc.* I first laid the back out as a disc the size of the ring and measured it with a text-size
    simulation: at the larger text sizes the lines no longer fit inside a circle. So the ring turns over to a card as
    wide as the list (at most 360dp) and the same height as the ring, which leaves room at every text size and moves
    nothing around it. Its text follows the phone's text size up to 1.3 times so the sum always fits; screen readers
    read all of it either way. (`ui/RingWhy.kt`)
  - *One side at a time.* Only one side is ever drawn: the front until the ring is edge-on, the back after it
    (`core/Flip.kt`, tested for every angle including one that is not a number, so the screen can never be blank or
    show both). The angle and the choice of side are read only while drawing, so the turn recomposes nothing.
  - *Tap, tap, TalkBack.* No ripple on the tap. A tap in the hand goes with it (a clear one turning over, a light
    one turning back; `Haptics.flip`). TalkBack reads the ring once, offers "Show how this adds up" as the tap's action, and reads the
    whole sum after it ("Spent today, minus Ksh 1,050"), with "Show the ring again" as the action then; "Look for new
    payments" is still in the actions menu. A tap while it is still turning reverses it from where it has got to.
    Under "Remove animations" it swaps at once.
  - *Camera.* The perspective of the turn is Android's default; nothing is set by hand. The reference says
    `cameraDistance` is in pixels and recommends a longer camera only for layers bigger than the camera distance, which
    this is not.
- **Tabs fade through** ◐: switching tabs fades the old screen out in 90 ms and the new one in over 210 ms (after the
  first 90), both drifting 24dp sideways towards the side the new tab is on, so you feel which way you went
  (`AnimatedContent` with `togetherWith`, in `ui/App.kt`; the numbers are in `Motion`). The add button pops in on Home
  and shrinks away on the other tabs. The editor still grows out of the button's exact place: that place is read from a
  frame around the button which keeps its full size while the button scales, so it is right whenever the button can be
  tapped. Under "Remove animations" both swap at once.
- **Haptics at 75% and 100% of the day** ☑ already built with the arrivals in 2.4: a payment that takes today past 75%
  of today's share gives one clear tap, past 100% a firm press, in place of the usual light tap (`DayMilestone`,
  `Haptics.milestone`, tested). Nothing more was needed. They follow the phone's touch-feedback setting.
- **Banners slide** ◐: every piece of Home's list now moves with the list's own animation (`Modifier.animateItem()`),
  not only the payments. When the backup, permission or missed-payments banner comes or goes, it fades and what is
  around it glides to make room, instead of the list jumping. I used the list's own animation and not
  `AnimatedVisibility`, because the banners are items in a `LazyColumn`, where a hidden `AnimatedVisibility` would still
  leave its gap behind; `animateItem` animates the gap as well. Under "Remove animations" they swap at once.
- **First-open entrance** ◐: once per app open (never on a tab switch or a turn of the phone, never under "Remove
  animations"), under 600 ms and cancellable.
  - *One clock.* `rememberEntranceClock` counts 0 to 600 ms and every piece of the list works out for itself how far
    along it is (`core/Entrance.kt`, tested): it fades in while rising 12dp, the ring first, then what is under it, then
    the rows, in turns 40 ms apart. Anything further down than the eighth turn shares the last one, because it is off
    screen anyway. Nothing recomposes while it runs: pieces read the clock only while drawing.
  - *It waits for the payments.* The clock holds at 0 until the payments have been read (at most a second), so the
    screen is not played out empty and then filled in. The bars of the week start at that same moment.
  - *Cancellable.* A touch that starts the list scrolling ends it on the spot, with everything in place.
  - *Handing over.* When it ends, each piece swaps its entrance for the list's own movement (banners slide above), so
    no extra layer is left on any row. The fade is applied to each thing drawn instead of to a copy of the whole piece,
    so the ring's glow is not cut off at its box while it fades.

## 3. The toolchain upgrade (ships first, on its own)

Why it must happen: the newest Compose (BOM `2026.11.01`, Compose 1.13) says outright *"this upgrade requires
Kotlin 2.2 (or newer) and compileSdk 37.1"*. The project is on Kotlin 2.0.21 and compileSdk 35, so Android Gradle
Plugin, Gradle, KSP, Room and the AndroidX libraries move with it. Several of these ideas (shared elements, wavy
progress, progressive blur) only exist in the newer libraries.

Pinned on 30 Nov 2026, each from an official page (listed in section 7):

| Piece | Before | Now | Why this version |
|---|---|---|---|
| Android Studio | any recent | **Rabbit 2 (2026.2.2)** or newer | Its row in the compatibility table reads AGP 7.1 to 9.5, and it is the current stable release. Older Studio releases stop at 9.4 or lower |
| JDK | 17 or 21 | 17 or newer (Studio's bundled one is fine) | AGP 9.5's minimum and default is 17; Gradle 9.6 runs on Java 17 to 26 |
| Android Gradle Plugin | 8.7.3 | **9.5.0** (Oct 2026) | The latest stable. 9.6 is still an alpha preview |
| Gradle | 8.9 | **9.6.1** | AGP 9.5 needs 9.6.0 at least (it is also its default); 9.6.1 is the first patch release of 9.6 |
| Kotlin | 2.0.21 | **2.4.21** | Compose needs 2.2 or newer. KSP 2.3.12 supports 2.3.20 to 2.4.x. Built-in Kotlin accepts 2.2.10 or newer. 2.4.21 is the latest stable |
| Kotlin plugin | `org.jetbrains.kotlin.android` | removed: Kotlin is built into AGP 9 | The "Migrate to built-in Kotlin" guide |
| Compose compiler plugin | 2.0.21 | **2.4.21** | Must equal the Kotlin version, and it is what lifts the built-in Kotlin from AGP's default 2.2.10 to 2.4.21 |
| KSP | 2.0.21-1.0.28 | **2.3.12** | Versions no longer carry Kotlin's; needs AGP 8.13 or newer |
| Room | 2.6.1 + room-ktx | **2.8.5**, runtime and compiler only | 2.7 added KSP2 support and merged room-ktx into room-runtime |
| Compose BOM | 2024.10.01 | **2026.11.01** | Compose 1.13, Animation 1.13.0, Material 3 1.5.0 |
| activity-compose | 1.9.3 | **1.13.0** | Current stable |
| lifecycle (runtime-compose, viewmodel-compose) | 2.8.7 | **2.11.1** | Current stable |
| core-ktx | 1.15.0 | **1.19.1** | Current stable |
| kotlinx-coroutines-android | 1.9.0 | **1.11.0** | Current stable |
| compileSdk | 35 | **37.1** | The Compose BOM's requirement |
| minSdk / targetSdk | 26 / 35 | unchanged | See the decisions below |

Decisions taken in this stage, so they are not a surprise later:
- **Room stays on version 2 (2.8.5), not Room 3.** Room 3 (3.0.3) is a different library: a new package
  (`androidx.room3`), a required SQLite driver, and DAO functions that must be `suspend` or return a `Flow`.
  Nothing in the motion plan needs it, and this database holds your real records, so moving to it is a separate,
  deliberate change. Say the word if you want it.
- **targetSdk stays at 35.** Raising it changes how Android treats the app at run time (including the text
  capture), which is not a build tool and should be tested on its own.
- **No switch that turns the new behaviour off** (`android.builtInKotlin=false`, `android.newDsl=false`) is used.
  The build files were moved to the new form instead.
- **No app code changed** in this stage. The app's calls were checked against the new libraries' release notes and
  nothing it uses was removed (details under "How each stage is checked").

Rules for this stage (the "no shortcuts" part):
- Every version number comes from an official page, and its source is written here.
- Build files are moved to the new way of doing things. No compatibility switch that turns the new behaviour
  off is used to get past an error.
- The upgrade is delivered as its own build, with no animation code in it. If it builds and runs, the motion work
  that follows cannot be blamed on the toolchain, and if it does not, the error is about the toolchain only.
- The database does not change shape: Room's schema version stays 1 and no migration is needed. The app's entities
  have no default values or type converters, and Room's 2.7 and 2.8 release notes mention no change to how a schema
  is hashed or created. A backup taken before the first install of the upgraded build covers the rest.

## 4. Stages

1. **Save this plan** ☑ (30 Nov: in the project and sent to you).
2. **Pin versions** ☑ from official pages, written into section 3.
3. **Toolchain upgrade** ◐ as its own build, with the Android Studio you need to install. Built and unit-tested on
   your machine on 30 Nov after one small fix (see the audit notes below). Not yet confirmed running on your phone.
4. **Foundations** ◐ (1 Dec): reduced-motion check (`LocalReducedMotion`, watching the phone's animation setting
   live), shared timing and spring constants (`Motion`), the haptics (`Haptics`), and the pure maths in `core/`
   with unit tests (collapse progress, scroll-spy day, scrub columns, digit roll plan, arrival and milestone rules,
   pull stretch, stagger). 197 unit tests pass; the phone-side file (`Motion.kt`) has not been built by you yet.
   `androidx.compose.animation:animation` is now a named dependency (the version comes from the Compose BOM),
   because the motion work uses it directly.
5. **Scroll ideas** ◐ (1 Dec): 2.1 and 2.2 are written and syntax-checked. Not yet built or run by you.
6. **Pull and drain** ◐ (1 Dec): 2.3 and 2.4 are written and checked the same way as stage 5. Not yet built or run
   by you.
7. **The editor transition** ◐ (2 Dec): 2.5 is written and checked the same way as stages 5 and 6, with a card driven
   by one number instead of `sharedBounds` (see 2.5 for why). 228 unit tests pass. Not yet built or run by you.
8. **Expressive pieces** ◐ (3 Dec): 2.6 and 2.7 are written and checked the same way as the earlier stages. 244 unit
   tests pass. The wavy ring's look at its scaled size, the blur's smoothness while scrolling and the shader on a real
   phone are things only a phone can show, so they are the first items of the Stage 8 checklist. Not yet built or run
   by you.
9. **Cheap extras** ◐ (4 Dec): 2.8 is written and checked the same way as the earlier stages. 270 unit tests pass.
   The ring turning over, the tab transition and the first-open entrance are things only a phone can show, so they are
   the first items of the Stage 9 checklist. Not yet built or run by you.
10. **Final pass** ◐ (4 Dec): performance, "Remove animations", TalkBack and dark mode were each audited across the
    whole `ui/` folder (the findings are under "What the final pass found" in section 5), the README and the on-device
    checklist were brought up to date, and all 270 unit tests and every static check were run again. It is a pass over
    the code, not a build: nothing has come back yet from you building or running the motion work (stages 5 to 9), and
    it could not be compiled where it was written, so the first real build of it is the next step.
11. **Haptics fix** ◐ (6 Dec): the first report from a real phone (a Samsung, 5 Dec) was that no tap could be felt.
    The taps had been asked for with Compose's newer types (`SegmentTick`, the toggles, the gesture thresholds), which
    exist but may be weaker or missing on some phones; whether that was the cause, or the phone's own settings, is
    not known yet. They now go through the view with the three classic types that every
    phone maker tunes for the keyboard and the navigation buttons (`KEYBOARD_TAP` light, `VIRTUAL_KEY` medium,
    `LONG_PRESS` firm). Settings has a new Vibration card: whether the phone's touch vibration is on and whether
    battery saver is (`TouchFeel`, tested), a "Try the taps" button that plays the three in turn, and a button to the
    phone's sound settings. The battery-saver line rests on what phone owners report, not on an official page, so the
    card says "many phones". 274 unit tests pass. Not yet confirmed on the phone: see section 6.
12. **Haptics fix, second round** ◐ (7 Dec): after stage 11 the phone reported that pull to refresh no longer
    vibrated. It had been felt in the first build (`GestureThresholdActivate` on reaching the threshold, `GestureEnd`
    on letting go) and went quiet when the taps moved to the three classic view types. Every tap is now built from
    the pair that was felt: light is `GestureEnd`, medium is `GestureThresholdActivate`, and firm is the medium one
    twice, 90 ms apart, because no third type is known to be felt. The classic types are no longer used. Not yet
    confirmed on the phone: see section 6.

## 5. How each stage is checked

My workspace has no Android compiler and no network for packages, so Android code is not compiled here. What I do
instead:
- Everything that is arithmetic (progress, mapping, digit plans, timing) lives in pure Kotlin under `core/` and is
  unit-tested on the JVM with the other tests (270 in all by the end of stage 9, 274 after the haptics fix).
- Android code is syntax-checked with the Kotlin compiler, and every API I use is taken from an official page,
  which is listed with the piece it belongs to.
- You build in Android Studio and paste any error. Each delivery comes with a short on-device checklist.
- The upgrade-only build stays available as a fallback, so a failure in the full build can be split in two.

### What the final pass found (4 Dec)

Read through the whole `ui/` folder, with a search for each kind of mistake rather than a skim:

- **Performance.** Every read of an animated value (`.value` on a `State`, an `Animatable`, a transition) is inside a
  draw, graphics-layer or layout block, inside `derivedStateOf` or `snapshotFlow`, or inside a gesture's coroutine.
  There is no `by animate...AsState` anywhere, which is the form that recomposes on every frame. The only values read
  while composing are ones that change rarely: the day the list is showing (it changes when a day heading passes the
  bar, and only the week card and the pinned bar read it), the phone's animation setting, and whether the first-open
  entrance is still running (read through `derivedStateOf`, so it flips once).
- **"Remove animations".** Everything Compose times itself (springs, tweens, `AnimatedContent`, `AnimatedVisibility`,
  `animateItem`, the scroll to a day) follows the animation scale and jumps to its end. Everything timed by hand
  checks `LocalReducedMotion`: the editor's growth, the entrance clock and the bars' stagger, the turn of the ring, the
  digit roll, the circling arc and the wave. The `delay` calls that are not movement are the search box's 200 ms wait
  before it filters, the 60 ms before the editor takes focus, and the two seconds a new payment stays marked; the ones
  that time movement (the entrance's wait, the bars' stagger, the digits' per-column delays) can only be reached when
  animations are on.
  **One mismatch was found and fixed:** the plan said the new-payment tint is skipped under "Remove animations", but
  the code only made it appear and vanish at once. It is now left out altogether, as written in 2.4 (the tap and the
  row dropping into place still happen). Finger-driven motion (the pull, the scrub, the back-swipe, the collapse of
  the ring while scrolling) stays on purpose, because it is the finger moving it and not the app.
- **TalkBack.** The ring is one element read as a whole, with a tap label ("Show how this adds up" and back) and the
  "Look for new payments" action; the back of the ring is read as one sentence and is never reachable as separate
  pieces; the pinned bar and the week card are single spoken summaries; the screen behind the editor is hidden while the
  editor is up; the add button, the clear-search button and the editor's close button have names, and decorative
  icons have none. Two things were added in this pass: each day's heading is now a real heading (name and total read
  together, and TalkBack's "headings" setting jumps from one day to the next), and a payment's row says what a tap does
  ("Edit payment", or "Add a reason" when it has none).
- **Dark mode.** The only colours written out by hand are the two themes in `Theme.kt` and the black of the editor's
  dimming (which is meant to be black in both). Everything else, including the ring, the glow, the wave, the week bars
  and the back of the ring, is taken from the theme, so it follows light and dark by itself. What only a phone can
  show is whether each looks right in dark; that is on the checklist.

### What the upgrade audit found (30 Nov)

All 139 distinct AndroidX imports in the app were matched against the release notes of the libraries they come from:
Material 3 (1.3 to 1.5), Compose Foundation and UI (1.7 to 1.13), and Room (2.7 and 2.8). The Kotlin code in `core/`
compiles with no deprecation warning, and a search of the whole app found none of the standard-library functions
that newer Kotlin has removed (such as `toLowerCase()` or `sumBy`).
- **Nothing the app calls was removed or renamed, and the real build agrees:** it compiled and the unit tests passed
  on your machine on 30 Nov. The one thing the audit could not see was a wrong import. `InsightsScreen.kt` imported
  `alignByBaseline` as if it were a top-level function, but it is a member of `Row`'s scope and needs no import.
  Kotlin 2.0 let that slide and Kotlin 2.4 fails the build on it. You removed the line and the call still works
  (it sits inside a `Row`). The same line is gone from the project here. From now on every new import is checked
  against the library's reference page before it goes in, because my workspace's older Kotlin compiler cannot
  catch this kind of mistake.
- The one thing that moved is `room-ktx`, which Room 2.7 merged into `room-runtime`: the `withTransaction` import
  stays as it is, and the separate dependency line was dropped.
- **Activity, lifecycle and core were not read line by line.** The app only uses their long-stable basics
  (`enableEdgeToEdge`, `collectAsStateWithLifecycle`, `viewModelScope`, `NotificationCompat`). If one of them did
  break, the build would name the line.
- **Room 2.7 and later generate Kotlin with strict nullability.** Every query in the app was checked: the ones that
  can find nothing already return a nullable type (`get`, `latestSmsTime`) or a list, so none can throw on an empty
  result.
- **Behaviour changes you may notice** (none of them is a bug):
  - Compose 1.13 plays the phone's tap sound when you press a clickable element, if "Touch sounds" is on in the
    phone's sound settings.
  - Material 3 1.4 colours the selected label in the bottom bar with the secondary colour instead of the plain text
    colour.
  - Material 3 1.4 makes inset-aware components keep clear of a display cut-out; the Scaffold's content padding
    adjusts by itself.

## 6. Things still to confirm against the docs while building

- ~~Exact names and parameters of the wavy progress indicators in Material 3 1.5.~~ Settled (3 Dec): the API reference
  name is `CircularWavyProgressIndicator` (the release notes' `WavyCircularProgressIndicator` is a slip). The determinate
  form takes `progress: () -> Float`, `color`, `trackColor`, `stroke`, `trackStroke`, `gapSize`, `amplitude`,
  `wavelength` and `waveSpeed`; `WavyProgressIndicatorDefaults` has `CircularContainerSize`, `CircularWavelength` and
  `CircularIndicatorTrackGapSize` as `Dp` values. The wavy indicators are stable in 1.5.
- ~~The exact shape of the progressive `Modifier.blur { }` API in Compose 1.13, and whether it can blur what is
  behind the bar or only the bar's own content.~~ Settled (3 Dec): `Modifier.blur(block: BlurScope.() -> Unit)`, where
  `BlurScope` has `size` (a `DpSize`), `blurRadiusSpec`, `edgeTreatment` and `alpha`; `BlurRadiusSpec.verticalGradient(stops)`
  takes 2 to 16 `BlurStop(fraction, radius)`; both live in `androidx.compose.ui.graphics.blur`. It blurs the composable it
  is applied to, not what is behind it, so it is applied to the list and no Haze is needed. Android 13 or later for a
  gradient; older phones ignore it.
- Whether the wave stops without a visible jump when `waveSpeed` goes to 0 at the end of its run (the library's phase
  handling is internal). On the Stage 8 checklist; if it snaps, the fix is to let the wave settle completely flat
  before it stops.
- ~~Which tick haptic constants exist on which Compose UI version.~~ They exist (since 1.8), but that was the wrong
  question: on the first real phone (a Samsung, 5 Dec) none of them was felt. They were replaced on 6 Dec (stage 11).
- Whether every tap is felt on your phone now that all of them are built from the pair the pull was felt with
  (stage 12), and whether the doubled "firm" one reads as firmer. The Vibration card in Settings plays light, medium
  and firm in turn and says whether the phone's own settings (touch vibration, battery saver) let taps through.
- ~~Units of `GraphicsLayerScope.cameraDistance`.~~ Settled (4 Dec): the reference says it is expressed in pixels, must be
  positive and defaults to `DefaultCameraDistance`. The ring leaves it at the default; no number is set by hand.
- Whether a tap lands on the ring while it is part-way through its turn, and how the default perspective looks at its
  widest on a real phone. On the Stage 9 checklist; if the perspective looks too strong, the fix is one `cameraDistance`
  line on the turning band.
- Whether the first-open entrance feels right at about half a second, and whether the wait for the payments is ever
  noticeable (it is capped at one second). On the Stage 9 checklist.
- Whether Android Gradle Plugin 9.5 only warns about `compileSdk 37.1` (its notes say the maximum it supports is
  "API level 37"). The way to write it is confirmed: `compileSdk { version = release(37) { minorApiLevel = 1 } }`.

## 7. Sources

Tool versions (section 3):
- Android Gradle Plugin 9.5 release notes: https://developer.android.com/build/releases/gradle-plugin
- AGP and Android Studio compatibility: https://developer.android.com/build/releases/about-agp
- AGP 9.0 release notes (new DSL, built-in Kotlin, changed properties): https://developer.android.com/build/releases/agp-9-0-0-release-notes
- Migrate to built-in Kotlin: https://developer.android.com/build/migrate-to-built-in-kotlin
- Kotlin releases: https://kotlinlang.org/docs/releases.html
- Kotlin Gradle plugin compatibility: https://kotlinlang.org/docs/gradle-configure-project.html
- KSP overview (supported versions): https://kotlinlang.org/docs/ksp-overview.html
- Gradle 9.6.1 release notes: https://docs.gradle.org/9.6.1/release-notes.html
- Gradle compatibility: https://docs.gradle.org/userguide/compatibility.html
- Room releases: https://developer.android.com/jetpack/androidx/releases/room and Room 3: https://developer.android.com/jetpack/androidx/releases/room3
- AndroidX latest versions: https://developer.android.com/jetpack/androidx/versions
- Compose BOM mapping: https://developer.android.com/jetpack/compose/bom/bom-mapping
- Writing a minor compileSdk: https://developer.android.com/about/versions/16/qpr2/setup-sdk and https://developer.android.com/reference/tools/gradle-api/com/android/build/api/dsl/CompileSdkSpec
- kotlinx.coroutines changes: https://github.com/Kotlin/kotlinx.coroutines/blob/master/CHANGES.md
- Android Studio releases: https://developer.android.com/studio/releases

Motion:
- Shared elements: https://developer.android.com/develop/ui/compose/animation/shared-elements
- Lists (`animateItem`, `stickyHeader`, `animateScrollToItem`): https://developer.android.com/develop/ui/compose/lists
- Compose performance best practices: https://developer.android.com/develop/ui/compose/performance/bestpractices
- Pull to refresh: https://developer.android.com/develop/ui/compose/components/pull-to-refresh
- Progress indicators: https://developer.android.com/develop/ui/compose/components/progress
- `CircularWavyProgressIndicator`: https://developer.android.com/reference/kotlin/androidx/compose/material3/CircularWavyProgressIndicator.composable
- `WavyProgressIndicatorDefaults`: https://kotlinlang.org/api/compose-multiplatform/material3/androidx.compose.material3/-wavy-progress-indicator-defaults/
- `Modifier.blur`, `BlurScope`, `BlurRadiusSpec`, `BlurStop` (Compose UI 1.13): https://developer.android.com/reference/kotlin/androidx/compose/ui/draw/blur.modifier,
  https://developer.android.com/reference/kotlin/androidx/compose/ui/graphics/blur/BlurRadiusSpec and the mirrors
  https://composables.com/jetpack-compose/androidx.compose.ui/ui/modifiers/blur,
  https://composables.com/jetpack-compose/androidx.compose.ui/ui-graphics/classes/BlurStop/api
- AGSL shaders: https://developer.android.com/develop/ui/views/graphics/agsl
- `GraphicsLayerScope` (`rotationY`, `cameraDistance`): https://composables.com/jetpack-compose/androidx.compose.ui/ui/interfaces/GraphicsLayerScope
- `Modifier.clickable` (the overload with `interactionSource` and `indication`, where `null` means no ripple):
  https://composables.com/jetpack-compose/androidx.compose.foundation/foundation/modifiers/clickable
- `itemsIndexed`: https://composables.com/jetpack-compose/androidx.compose.foundation/foundation/functions/itemsIndexed
- `Density(density, fontScale)`: https://composables.com/jetpack-compose/androidx.compose.ui/ui-unit/functions/Density
- Compose Animation releases: https://developer.android.com/jetpack/androidx/releases/compose-animation
- Compose Material 3 releases: https://developer.android.com/jetpack/androidx/releases/compose-material3
- Jetpack Compose November 2026 release: https://developer.android.com/blog/posts/jetpack-compose-november-2026-release
- Haze (blur): https://chrisbanes.github.io/haze/latest/blur/usage/
- HapticFeedbackType reference: https://composables.com (HapticFeedbackType)
- Androidify (expressive motion in a real app): https://android-developers.googleblog.com/2025/05/androidify-building-delightful-ui-with-compose.html
- Reduced motion on Android: https://dev.to/eevajonnapanula/android-animations-and-reduced-motion-2em2
- iOS Weather header in Compose: https://medium.com/@eloorus/jetpack-compose-header-animation-like-in-ios-weather-app-b65af47c7bbc
- Coinbase RollingNumber: https://cds.coinbase.com/components/numbers/RollingNumber/
- Robinhood and Material: https://design.google/library/robinhood-investing-material
- Monzo animation case study: https://lottielab.com/case-studies/monzo
- Apple Human Interface Guidelines, Motion: https://developer.apple.com/design/human-interface-guidelines/motion

Haptics (stage 11):
- Add haptic feedback to events (`View.performHapticFeedback`, and that it follows the user's settings): https://developer.android.com/develop/ui/views/haptics/haptic-feedback
- HapticFeedbackConstants reference: https://developer.android.com/reference/android/view/HapticFeedbackConstants.html
- Where a Samsung keeps its touch vibration switch (One UI 3 steps, names vary by version): https://www.techbone.net/samsung/galaxy/touch-interaction-vibration
