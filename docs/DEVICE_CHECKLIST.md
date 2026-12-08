# What to try on the phone

A short list for each stage of the motion work (see `MOTION_PLAN.md`). The unit tests cover the arithmetic; only a
phone can tell whether the motion feels right. Tick what works, and tell me about anything that does not, with a
screen recording if you can.

Before you start: install over the previous build (do not uninstall, your payments stay), and take a backup first
(Settings, Back up).

## First five minutes (none of the motion work has been confirmed on a phone yet, so start here)

If the build itself fails, send me the first red error from the Build panel (file, line and message) and nothing
else; the earlier zips (`-build1` to `-build5`, and `-upgrade-only`) let me find which stage it came from. If it builds,
these six show at once whether the big pieces work, and the stages below have the detail for each.

- [ ] Home opens, with the ring first and your payments under it, and nothing flickers or goes blank.
- [ ] Scroll down: the ring tucks into a slim bar at the top. Scroll up: it comes back.
- [ ] Tap a payment: a card grows out of it. The cross at the top left shrinks it back.
- [ ] Tap the big ring: it turns over to show how the number adds up. Tap again: it turns back.
- [ ] Tap Insights, then Settings, then Home: the screens fade through and nothing sticks half-way.
- [ ] Settings > Vibration says whether your phone lets touch vibration through. Tap **Try the taps**: you should
      feel three taps one after another (light, medium, and a firm double press). Tell me which of the three you feel:
      all, some or none.

## Stage 5: the ring follows you down, and the chart talks to the list

- [ ] Scroll down slowly: the big ring shrinks and fades while a slim bar takes its place at the top (a small ring,
      "Ksh X left today", and a little week chart).
- [ ] Scroll back up: it grows back, tied to your finger, never lagging.
- [ ] Keep scrolling through older days: the second line of the bar shows the day you are at with its total, and the
      matching little bar lights up.
- [ ] Drag a finger across the little bars: the list glides to that day and you feel a light tap on each bar.
- [ ] Tap one bar: the list goes to that day.
- [ ] A vertical swipe on the list still scrolls; only sideways drags on the bars scrub.
- [ ] Tapping the bar itself does not open the row hiding underneath it.
- [ ] With a very short list (one or two payments) nothing jumps.

## Stage 6: pull to look for new payments, and the drain

Pull
- [ ] Pull down from the top: the whole list follows your finger like a rubber band, and words appear in the gap.
- [ ] You feel a clear tap when the pull is long enough ("Let go to look"), and a light one when you let go.
- [ ] While it looks, a pale arc circles the ring, then a message appears ("Caught up on N" or "Nothing new").
- [ ] Pull a little and let go before the tap: nothing happens.
- [ ] Pull while the app has no permission to read texts: the message says so, and does not say "caught up".
- [ ] TalkBack: the ring (or the pinned bar) offers the action "Look for new payments".

Drain (a payment arriving while Home is open: send yourself an M-Pesa test text, or use the notification test if you
have one)
- [ ] The new row drops in at the top of today with a soft tint that comes up quickly, stays for about two seconds and
      then fades away.
- [ ] The digits in the ring roll like an odometer, only the ones that changed, and the arc eases to its new length.
- [ ] Today's little bar springs to its new height.
- [ ] One light tap. If that payment took today past 75% of today's share, a clearer tap instead, and past 100% a
      firm press.
- [ ] Three payments close together end on the right total, with no flicker.
- [ ] Switching Today / Week / Month rearranges the rows in place and the totals roll.
- [ ] Opening the app fresh does not light up old rows.

Remove animations (Settings, Accessibility, "Remove animations", or Developer options, "Animator duration scale: off")
- [ ] Digits swap with no roll, no tint, no circling arc; the hint words still say it is looking. Taps still work.

Light and dark mode
- [ ] The pinned bar, the hint and the tint read clearly in both.

## Stage 7: the row grows into its editor

Opening
- [ ] Tap a payment's row: a card grows out of that row until it fills the screen, with its corners easing to square,
      and the form fades in as it gets there. About a third of a second.
- [ ] Tap a row that is half hidden under the pinned bar: it grows from the part you can see.
- [ ] Tap the add button: the card grows out of the button.
- [ ] Tap the notification for a payment (app closed, then app open): the editor opens on that payment. With the app
      already open it grows from the middle of the screen, or from the row if it is showing.
- [ ] The cursor moves into the reason box (or the amount box, for new cash spending) only after the card has finished
      growing, and the keyboard rises then.
- [ ] While it grows, a quick second tap does nothing (no hidden Save or Delete).

Closing
- [ ] The cross at the top left closes it without saving, and the card shrinks back onto its row.
- [ ] Save closes it and shrinks back onto the row, which now shows the reason.
- [ ] Delete this payment closes it, shows the Undo message, and Undo brings the payment back.
- [ ] The keyboard goes away first as the card starts to shrink.
- [ ] Back gesture: drag slowly from the edge and the card follows your finger, a little smaller as you go. Let go
      after a long swipe and it shrinks home; swipe back toward the edge (or let go early) and it springs back open.
- [ ] The 3-button Back (if your phone uses it) closes it the same way.
- [ ] While it is open nothing behind it reacts to touches: tap where the tabs and the list were, and nothing happens.

Other
- [ ] Turn the phone sideways with the editor open: it stays open (what you typed is not kept, which is expected).
- [ ] The card covers the status bar and the navigation bar's area, with the form kept clear of them.
- [ ] Every editing path still works: change the category, switch "Count in my spending" off, add cash spending with
      an amount only, and with a missing amount (the message appears and the cursor goes back to the box).
- [ ] TalkBack: opening announces "Edit payment" (or "Add cash spending"), the screen behind cannot be reached, and
      after closing you can move around Home again.
- [ ] Remove animations: the editor appears and disappears at once, with no dimming.
- [ ] Light and dark mode: the card colour, the dimming around it and the form all read clearly.

## Stage 8: the wavy ring, the frosted bar and the glow

Three of these I could not see from here, so please look closely and tell me about anything that looks off, with a
screenshot or a short recording. The first four boxes are the ones I am least sure of.

The wavy ring (only when you are over today's share or the month)
- [ ] Spend past today's share (add cash spending bigger than what is left today, or wait for a payment that does it).
      As the ring fills in the warning colour its edge turns wavy: the wave rises, travels round for about four
      seconds, then settles into a gentle wave that stands still.
- [ ] When the wave stops there is no jump: the ring does not snap or shift at that moment.
- [ ] The wavy ring is about the size and thickness of the plain ring it replaced, and the amount in the middle still
      has room. (If it looks too small, too thin or too busy, tell me which.)
- [ ] The still wave looks good and not messy: not too deep, not too tight.
- [ ] Go to another tab and back, or scroll the ring out of sight and back: the still wave is there and it does not
      start moving again. To see the wave run again, close the app completely and open it again.
- [ ] Delete the payment that put you over (and Undo it): the ring goes back to the plain smooth ring and back.
- [ ] Remove animations: when over, the ring is the plain smooth ring and does not wave.
- [ ] TalkBack: the ring reads the same words as before, once, with no extra percentage.

The glow
- [ ] A soft halo in the ring's colour around the filled part of the arc, not around the empty part. Subtle, not a neon
      outline.
- [ ] It is not cut off in a hard line under the date at the top of the screen.
- [ ] While you scroll it shrinks and fades with the ring: no square edge and no leftover halo.
- [ ] It is visible but soft in both light and dark mode.
- [ ] Nothing moves on Home once the wave has finished.

The frosted bar (needs Android 13 or later; on older phones the bar stays solid and nothing else changes)
- [ ] Scroll down slowly: rows blur as they slide up under the bar at the top, strongest at the very top edge and gone
      just under the bar, so they dissolve instead of being cut off.
- [ ] The bar's own words ("Ksh X left today", the day line) stay easy to read over any row, in light and dark.
- [ ] Scrolling stays smooth with the blur on, including a fast fling. If it stutters, tell me which phone you use.
- [ ] At the very top of the list nothing is blurred.
- [ ] Tapping the bar still never opens the row under it.
- [ ] Pulling down to look for new payments still works.
- [ ] The editor still grows out of a row and is not blurred.

## Stage 9: the small extras

Four small things. The ring turning over and the first-open entrance are the two I am least sure of, so please look
closely at those and tell me about anything that looks off, with a short recording.

Tap the ring to see how it adds up
- [ ] Tap the big ring: it turns over, in under half a second, to a card with a few lines of figures: what was left of
      the month's budget when today began, shared over the days left, minus what you have spent today, and the answer
      ("Safe to spend") under a thin line. Tap the card and it turns back.
- [ ] The last line is exactly the number the ring showed, and the lines add up on screen to the shilling.
- [ ] You feel a clearer tap as it turns over and a lighter one as it turns back.
- [ ] Nothing around the ring jumps while it turns, and the card is as tall as the ring.
- [ ] The turn does not look squashed or oddly stretched at its edges. (The perspective is Android's default; if it
      looks too strong, tell me.)
- [ ] Tap again while it is still turning: it reverses from where it is, with no jump.
- [ ] Over today's share: the card shows today's share, what you spent, how far over, and what is left for the month.
      Over the month: the budget, what you spent, and how far over.
- [ ] With no monthly budget set the ring does not turn at all (there is no sum to show).
- [ ] Add cash spending while the card is showing: the figures on the card change to match.
- [ ] Make the phone's text size one of the largest (Settings, Display, Font size): the card's words get bigger but
      stay inside the card, and nothing is cut off.
- [ ] TalkBack: the ring is read once, as a button. After the tap it reads the whole sum ("Spent today, minus Ksh ..."),
      and the tap then offers "Show the ring again". "Look for new payments" is still in the actions menu.
- [ ] Remove animations: the ring swaps to the card and back at once.
- [ ] Light and dark mode: the card's colour and words read clearly.

Switching tabs
- [ ] Tap Insights, then Settings, then Home: each screen fades out quickly and the next fades in while drifting a
      little from the side its tab is on; going back drifts the other way.
- [ ] It feels quick (about a third of a second), and nothing flashes white or black in between.
- [ ] The add button pops in when you reach Home and shrinks away on the other tabs.
- [ ] Tap the add button, including right after switching to Home: the editor still grows out of the button, and
      closing it shrinks back onto the button.
- [ ] Tap tabs quickly one after another: it never sticks half-way or shows two screens at once.
- [ ] Remove animations: tabs and the button swap at once.

Banners and new rows
- [ ] When a banner comes or goes (tap "Not now" on the backup reminder, or give the last payment that needs a reason
      its reason), it fades and everything under it glides to make room, instead of jumping.
- [ ] Add cash spending: its row drops in and the rows below slide down.
- [ ] Take away the app's SMS permission in the phone's settings and come back: the setup card at the top slides in and
      pushes the rest down.

First open
- [ ] Close the app completely (swipe it away) and open it: the ring first, then the cards under it, then the rows
      settle in from the top down, each fading in while rising a little; the bars of the week rise at the same time.
      It is over in about half a second.
- [ ] Nothing is blank for a noticeable time before it starts, and no old numbers flash first.
- [ ] The ring's glow is not cut off in a hard line while it fades in.
- [ ] Touch the screen and scroll while it plays: it stops at once and everything is where it belongs.
- [ ] Switch tabs and back, or turn the phone: it does not play again. Close the app completely and open it: it does.
- [ ] Remove animations: no entrance, everything is simply there.

## Stage 10: the whole app, three ways

The last pass was over the code, so these are the same app seen three ways. Each one is quick once the stages above
have been looked at.

Remove animations on (Settings, Accessibility, "Remove animations", or Developer options, "Animator duration scale: off")
- [ ] Go through Home, Insights and Settings: nothing fades, slides, rolls, waves or turns by itself. A new payment
      appears in place with no tint (you still feel the tap), the ring and the card swap at once, tabs swap at once.
- [ ] Things your finger moves still follow your finger: the pull at the top of the list, dragging across the little
      bars, the back swipe on the editor, the ring tucking into the bar as you scroll.
- [ ] Turn the setting off again without restarting the app: the motion comes back (the app watches the setting).

Dark mode, on every screen
- [ ] Home: the ring, its glow and the wavy edge, the card on the back of the ring, the week bars, the pinned bar and
      the rows all read clearly, and the frosted edge of the bar does not look grey or muddy.
- [ ] Editor: the card, the form and the dimming around it. Tabs: nothing flashes white while switching.

TalkBack
- [ ] Set TalkBack's reading controls to "Headings" and swipe down: it goes from one day's heading to the next, reading
      the day and its total together ("Today, Ksh ..., heading").
- [ ] On a payment, TalkBack says what a tap does: "double tap to edit payment", or "double tap to add a reason" when
      it has none.
- [ ] Double tap the ring: you hear the sum read out in full. If it says nothing after the tap, tell me; the fix is to
      announce the change.

Smoothness (Developer options, "Profile HWUI rendering", "On screen as bars")
- [ ] Fling through a long month: the bars stay mostly under the green line. A fling with the frosted bar showing is
      the hardest case; if it stutters, tell me which phone you use.
- [ ] Leave Home still for a minute with nothing happening and not over today's share: no new bars are drawn, so
      nothing on Home is moving by itself.
