# FaceKey: Google Stitch prompts (Face ID-inspired UI)

How to use: create a **Mobile** project in Stitch. Paste **Prompt 0** first to set the style,
then each screen prompt one at a time (each also repeats a one-line style reminder, so it
works on its own too). Text in quotes is the exact copy used in the app; keep it.

> Style is *inspired by* iOS Face ID setup: black scanning screens, circular camera window,
> ring of tick marks that light up green. Do **not** use Apple's Face ID glyph, the name
> "Face ID", SF Pro, or Apple logos (trademark + Play Store policy). Use an original face glyph.

---

## Prompt 0: Design system (paste first)

```
Design system for "FaceKey", an Android passkey manager that unlocks passkeys with a face scan.
Aesthetic: calm, premium, minimal, inspired by iPhone Face ID setup and iOS Settings, but on Android.

Two modes:
1) SCAN screens (camera): pure black background #000000, white text, a large circular camera
   window in the upper-middle of the screen, surrounded by a ring of 72 thin radial tick marks
   (short white lines at 40% opacity). Ticks turn bright green #32D74B as progress fills.
   Large centered instruction text below the circle (22sp, semi-bold), smaller grey helper text
   (15sp, #8E8E93). Buttons are text-only at the bottom: white or green.
2) SETTINGS screens: iOS "inset grouped" style. Background #F2F2F7 (light) / #000000 (dark).
   White / #1C1C1E rounded cards (radius 14dp) holding rows separated by hairline dividers,
   small uppercase grey section headers above each card, large bold page title (34sp)
   that collapses on scroll. Rows: 52dp tall, left icon in a 30dp rounded-square tinted tile,
   label, right-side value in grey and a chevron.

Accent: green #32D74B for success/face; blue #0A84FF for links/primary buttons;
red #FF453A for destructive. Font: Inter (or Google Sans), tight letter spacing on titles.
Primary button: full-width, 52dp, radius 14dp, blue fill, white label.
Original app glyph: a minimal rounded-square face outline with two dots and a short smile line,
thin 2dp strokes (NOT Apple's Face ID icon).
Generous whitespace, no drop shadows, subtle 200ms fades. Android phone frame 412x915.
Provide light and dark variants of settings screens; scan screens are always black.
```

---

## 1. Onboarding (first launch)

```
FaceKey onboarding screen, iOS-inspired Android design, light and dark variants.
Top: original FaceKey glyph (rounded-square face outline, two dots, smile line) 72dp, centered,
inside a soft green radial glow. Title "Welcome to FaceKey" (34sp bold, centered).
Subtitle: "FaceKey stores your passkeys and lets you sign in with your face when your fingers
are oily or wet." (17sp, grey, centered, max 3 lines).
Below: an inset grouped card with 3 step rows, each with a numbered circle on the left:
1 "Turn on FaceKey as a passkey provider", helper "Choose FaceKey under Passwords, passkeys &
  accounts", trailing small blue pill button "Open settings".
2 "Set up face scan", helper "Optional · lets you sign in with your face", trailing pill "Set up".
3 "Try it", helper "Create a passkey on webauthn.io", trailing pill "Open".
Show step 1 in its completed state: green filled check circle instead of the number,
helper text "Done", pill hidden.
Bottom: full-width blue primary button "Done". Respect safe areas.
```

## 2. Settings / home

```
FaceKey main settings screen, iOS Settings "inset grouped" style on Android, light and dark.
Large title "FaceKey". Sections (uppercase grey headers, rounded white cards):

STATUS card: a hero row with the FaceKey glyph in a green tile,
"FaceKey is on" (bold) + "Passkey provider active" (grey). Second row: green dot +
"Face unlock: active for about 32 more min". Show an alternate state below the fold as a
variant: red dot "FaceKey is off" with blue button "Turn on FaceKey".

FACE SCAN card: row "Face scan", value "Set up 3 Dec 2026", chevron.
Row "Redo face scan" (blue text). Row "Delete face data" (red text).

FACE UNLOCK card: row "Unlock window", value "45 min", chevron.
Row "Lock now", with a lock icon tile. Footer text in grey under the card:
"After fingerprint or PIN, face unlock works for 45 min. 3 failed face attempts lock it until
the next fingerprint or PIN."

PASSKEYS card: row "Passkeys", value "12", chevron.

APP card: toggle row "Show FaceKey in app drawer" (green iOS-style switch, on).
Footer: "Everything stays on this phone. Your face is stored only as an encrypted numeric
template, never as photos." Version "FaceKey 0.1.0" centered in small grey text at the bottom.
```

## 3. Passkeys list

```
FaceKey "Passkeys" screen, iOS inset grouped list on Android, light and dark.
Large title "Passkeys" with count "12" in grey next to it, back chevron "FaceKey" top-left.
Rounded search field under the title: "Search sites or usernames" with magnifier icon.
One inset card containing rows (64dp): left 40dp circular avatar with the site's first letter
on a soft pastel tint, title = site (e.g. "github.com"), subtitle = username "ramiz",
right side small grey text "Last used today" and a chevron.
Rows: github.com, google.com, webauthn.io, mohammadramiz.in, amazon.in, x.com.
Also design the empty state variant: centered thin-line key icon, "No passkeys yet",
grey helper "Create one on a site like webauthn.io and choose FaceKey."
```

## 4. Passkey detail + delete

```
FaceKey passkey detail as an iOS-style bottom sheet on Android (rounded top corners 20dp,
grab handle), light and dark. Header: large site avatar letter "G" in a pastel circle,
title "github.com". Inset card with rows: "Username" — "ramiz"; "Name" — "Ramiz";
"Created" — "3 Dec 2026"; "Last used" — "Today". Grey note: "Stored only on this phone."
Bottom: full-width red text button "Delete passkey".
Second state: iOS-style centered alert "Delete passkey?" with body
"You won't be able to sign in to github.com as ramiz with this passkey. Make sure you have
another way to sign in, and remove it from the site's settings too." Buttons side by side:
"Cancel" (blue) and "Delete" (red, bold).
```

## 5. Face scan consent

```
FaceKey "Set up face scan" intro screen, black background, white text, Face ID setup inspired.
Center: the original FaceKey face glyph drawn large (120dp) in thin white strokes, with a
faint circular ring of 72 grey tick marks around it.
Title "Set up face scan" (28sp bold). Body (17sp, #8E8E93), as short lines with small icons:
"Scans your face from the front and 8 angles"
"Processed only on this phone — nothing is uploaded"
"Saved as an encrypted template, never as photos"
"Delete it any time in settings"
Small amber note: "Less secure than fingerprint. Works only for a while after fingerprint or PIN."
Bottom: full-width white button with black label "I agree" and a text button "Not now" below.
```

## 6. Enrollment: look straight

```
FaceKey face enrollment, step 1, always black background, Face ID setup inspired.
Upper-middle: large circular live camera window (diameter ~75% of screen width) showing a
person's face looking straight, with a thin white circle outline.
Around it: ring of 72 thin radial tick marks, all grey at 40% opacity (nothing captured yet).
Below the circle: instruction "Look straight at the camera" (22sp semi-bold, white),
helper "Position your face inside the circle" (15sp grey).
Bottom: text button "Cancel" (white). Top-left: nothing; minimal status bar.
Variant B (captured): the circle outline turns green #32D74B with a soft green glow, helper
changes to "Keep looking straight".
```

## 7. Enrollment: move in a circle (main moment)

```
FaceKey face enrollment, step 2, black background, Face ID enrollment ring style.
Same circular camera window with the face turned slightly up-left.
Ring of 72 radial ticks around the circle, grouped into 8 arcs of 9 ticks (one per direction:
right, down-right, down, down-left, left, up-left, up, up-right). Show progress: 5 arcs
filled bright green #32D74B (ticks slightly longer when filled), the "up-left" arc glowing white
as the active direction, 2 arcs still grey.
Instruction: "Slowly move your head in a circle" (22sp white). Helper changes by state; show
these as small variants: "Hold still", "More light, please", "Move closer",
"Keep your eyes open", "Only one face should be visible".
Bottom: "Cancel". Small segmented progress hint under the helper: "5 of 8 angles".
```

## 8. Enrollment complete

```
FaceKey face enrollment complete, black background.
The circle now shows a large green check mark (thin rounded strokes) where the camera was,
with all 72 ticks green, gently glowing.
Title "Face scan saved" (28sp bold white), helper "You can now unlock passkeys with your face
for a while after fingerprint or PIN." (grey). Bottom: full-width green button "Done"
(black label).
```

## 9. Passkey sign-in: face check

```
FaceKey face verification shown when a website asks for a passkey. Full-screen, black.
Top: small rounded pill with site info: site avatar "G" + "github.com · ramiz".
Circular camera window with ring of 72 ticks. Challenge: 3 steps.
Show step 2 of 3: one arc (up-right) highlighted white with a small white arrow pointing
outward in that direction; the circle outline is already green (step 1 "look straight" passed).
Instruction: "Turn your head up-right" (22sp white). Helper: "Step 2 of 3".
Bottom row of text buttons: "Use PIN" (left, blue) and "Cancel" (right, white).
Variant: retry state with an amber banner at the top "Didn't work (face didn't match). Try again."
```

## 10. Sign-in result states

```
FaceKey face verification result states, black background, 3 variants side by side:
A) Success: circle fills with a green check, ring all green, text "Signed in" — screen
   auto-dismisses (show a subtle fade).
B) Failed attempt: the circle shakes (show as motion blur lines), ring ticks flash red #FF453A,
   text "Face not recognized", helper "Try again or use PIN", buttons "Try again" (white) and
   "Use PIN" (blue).
C) Locked: lock glyph inside the circle, ring grey, text "Too many face attempts",
   helper "Use fingerprint or PIN to continue", primary blue button "Use fingerprint or PIN".
```

## 11. Unlock window picker

```
FaceKey "Face unlock window" iOS-style bottom sheet on Android, light and dark.
Title "Face unlock window", explanation in grey: "How long face unlock works after you use
fingerprint or PIN."
Inset card with 5 radio rows: "15 minutes", "30 minutes", "45 minutes" (selected, blue check
on the right), "1 hour", "2 hours". Footer note: "Shorter is safer."
```

## 12. Error / permission states

```
FaceKey error states, black scan style, 3 variants:
A) Camera permission needed: crossed-out camera glyph in the circle, title "Camera access needed",
   body "FaceKey uses the camera only to scan your face, on this phone.", buttons
   "Open settings" (white) and "Not now".
B) Face models missing (developer build): warning glyph, title "Face models not found",
   body "Add face_landmarker.task and face_embedder.tflite to the app's assets."
C) No screen lock: padlock glyph, title "Set a screen lock first",
   body "Face unlock works on top of your fingerprint or PIN."
```

---

### Mapping back to code
| Stitch screen | Code |
|---|---|
| 1 Onboarding | `ui/OnboardingActivity` + `activity_onboarding.xml` |
| 2 Settings | `ui/SettingsActivity` + `activity_settings.xml` |
| 3–4 Passkeys | `ui/PasskeysActivity` + `item_passkey.xml` |
| 5 Consent | `EnrollActivity.showConsent()` (move to a real screen) |
| 6–8 Enrollment | `EnrollActivity` + `EnrollRingView` (8 slots → 8 arcs of 9 ticks) |
| 9–10 Verify | `FaceVerifyDialog` + `EnrollRingView` |
| 11 Window picker | `SettingsActivity.chooseWindow()` |
| 12 Errors | `EnrollActivity.fail()` / settings states |

Export each screen's HTML/PNG from Stitch and send them; I'll port them to the XML layouts
and update `EnrollRingView` to the tick-mark ring.
