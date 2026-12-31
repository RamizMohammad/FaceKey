# FaceKey website: design direction

## Aim

Look like a product site from a large software company: calm, confident and precise. The words stay exactly as in the site prompt; the design does the work.

## References and what was taken from them

Looked at, not copied:

- **1Password, passkeys page:** one clear H1, short explainer sections under H2s, product images placed right under the text they support, H3s for sub-points.
- **Proton Pass, passkeys page:** a phone mockup in the hero, centred sections, plain wording of limits.
- **The Bluejack recording:** a ring of small items turning slowly in 3D, and a huge wordmark. Here the 72-tick ring orbits the phone in the hero, and the wordmark sits at the foot of every page.
- **FaceKey's own walkthrough slides:** cobalt panels, white type, and the app screens. The hero uses the same cobalt so the site and the app feel like one product.

Common patterns used: a sticky translucent header, a strong hero with the product in it, a 12-column-style grid with generous section spacing, cards with thin borders and soft shadows, an eyebrow label above each section heading, documentation pages with a sticky contents list, and dark mode driven by colour tokens.

## Palette

| Token | Light | Dark | Use |
|---|---|---|---|
| Cobalt | #1B45D6 | #8FAAFF | Links, active page, eyebrows, ring, wordmark |
| Cobalt 700 | #1537AD | #B3C6FF | Link hover |
| Cobalt 50 | #EEF2FD | #0E1530 | Soft panels: note, active nav pill, placeholders |
| Hero | #1B45D6 | #0B1A5C | Hero background (white text) |
| Background | #FFFFFF | #000000 | Page |
| Surface | #F6F8FC | #0B0B0D | Tinted sections, page heads, footer |
| Text | #0F1730 | #F5F5F7 | Body text |
| Muted | #5A6380 | #A1A1A6 | Secondary text |
| Line | #E3E7F1 | #232327 | Dividers, card borders |

Contrast: text 17.7:1, muted 5.9:1 (5.6:1 on Surface), cobalt links 7.3:1, white on the hero 7.3:1; dark mode text 19.3:1, muted 8.2:1, links 9.4:1.

## Type

Inter Tight for headings, Inter for text, both served from the site.

| Role | Size | Weight |
|---|---|---|
| Display (Home H1) | 40 to 72px, fluid | Inter Tight 700, tracking −3% |
| H1 | 36 to 56px | Inter Tight 700 |
| H2 | 28 to 40px | Inter Tight 700 |
| H3 | 20px | Inter Tight 600 |
| Body | 17px, line height 1.6, up to 70 characters | Inter 400 |
| Small | 14px | Inter |
| Eyebrow | 13px caps, tracking 8% | Inter 600 |

## Shape and space

Radii 8, 16 and 24px; buttons and pills fully rounded. Sections 64 to 120px apart. App screens sit in a navy device frame with a soft shadow.

## App screens

Cropped from the walkthrough PDF at 600px wide (WebP), in `assets/screens/`. Alt text follows the PDF's captions.

| Page | Section | Screens |
|---|---|---|
| Home | Hero | Home screen with the countdown ring |
| Home | How it works | First screen, scan in a circle, scan saved |
| Home | Inside the app | Signing in, signed in, passkey list, settings (dark screen in dark mode) |
| Technical details | When your face is accepted | Missed match, face unlock paused |
| Technical details | Face scan | Look straight, move in a circle, scan saved, too dark |
| Technical details | What is stored | Passkey list, one passkey |
| Our promise | Beside the lists | Consent screen, settings |

The "Switch to white light" screen is left out, because the site prompt does not mention the coloured-light pause.

## Tactile layer

Surfaces are meant to feel like physical objects you can press.

- **Depth:** raised surfaces (cards, steps, panels, tables) use a stack of three soft shadows plus a 1px inner highlight on the top edge, in place of flat borders. Lifted states use a deeper stack.
- **Grain:** tinted sections, page heads, the footer and the hero carry a very light noise texture (inline SVG, about 5% opacity), so large areas read as card rather than flat colour.
- **Hero light:** the cobalt hero is lit from the top left with a soft highlight and shaded at the bottom right.
- **Press and lift:** buttons, page cards, step cards, nav pills, contents links and the motion switch rise 2 to 4px on hover with a small spring (cubic-bezier 0.34, 1.56, 0.64, 1) and press in on touch (moved down 1px, scaled to 98%, with an inner shadow). The phone in each step slides up as its card lifts.
- **Phone frames:** a machined bezel with a diagonal sheen, an inner highlight, side buttons, and the screen set slightly into the frame.
- **Wells:** step numbers, the active nav pill, the note and the placeholders are slightly sunken.
- **Off switches:** every lift and press stops when the device asks for reduced motion, and hover lifts are off on touch screens. Focus outlines stay visible on every control.

## Stack and interaction layer (React)

The site is Vite + React + TypeScript + Tailwind CSS v4 + Motion, prerendered to static HTML. The interactive pieces are written for this site in the spirit of odiaui (odiaui's registry could not be reached from the build environment, so none of its code is used):

- **Moving heading letters (Home):** each letter of the heading rises into place in turn when the page opens, then leans toward the pointer as it passes, on a spring. Screen readers get the plain sentence.
- **Dock navigation:** the four pages sit in one sunken tray; a raised pill rests under the current page and glides to the link under the pointer or keyboard focus, and the hovered link swells slightly.
- **Phone tilt:** app screens tilt toward the pointer in 3D on a spring, like a phone turned in the hand. Only with a mouse or trackpad.
- **Reveal on scroll:** sections below the fold lift into place as they come into view. The prerendered page shows everything, so nothing stays hidden without script.
- **Contents marker (Technical details):** a cobalt marker slides to the section being read.
- **Tick ring:** the orbiting 72-tick ring, now a React component.

All of it turns off for reduced motion (Motion's reducedMotion setting plus CSS media queries).

## Home animation system (after the Moonpail reference)

Home now runs as three scroll scenes, with app screens in the role the bottles play in the reference. Nothing is copied from it; only the way the scenes move.

1. **Intro, dark navy:** the heading, text and buttons sit top left; below them twelve app screens stand in a long row that recedes into the distance to the right, each phone bobbing gently. As the page scrolls, the row swings round toward the viewer and slides away (Motion `useScroll` and `useTransform`).
2. **How it works, pinned:** the section is about three screens tall and its content stays put while you scroll. A large phone on the left tilts slightly and changes screen for each step; the three steps on the right highlight one at a time (the others fade to grey); a rail of numbered markers on the far left shows progress; the tick ring behind the phone fills from a third to all 72 ticks; and two lines of soft, blurred words from the prompt ("On your phone", "Face scan") drift in opposite directions behind everything.
3. **Inside the app, carousel:** on a light blue field, the screens sit in a row; the chosen one rises to the centre, grows and stands on a soft glow while the rest step back. A big title slides up to swap (Scan, Unlock window, Sign in, Matched, Paused, Passkeys, Settings, Consent, from the walkthrough's captions), with a short line under it. Previous and next buttons, a counter, arrow keys, or a click on any phone move it. A huge blurred "FaceKey" sits behind.

The orbiting ring from the Bluejack pass is replaced by the filling ring in the pinned story.

Reduced motion: the row stops bobbing, the story is no longer pinned and every step is shown in full, and Motion drops the springs and slides.

## Structure (current)

- **Home (/)** is three full-screen panels in a fixed frame, in this order: Home, How it works, Inside the app, then the footer at the end of the last panel. The browser page itself never scrolls; the wheel, a swipe, Page Up/Down or the arrow keys move one panel at a time, and #home, #how and #inside link straight to a panel. A progress bar on the header's edge and a counter ("02/03 How it works") show where you are.
- **Technical details (/technical/), Our promise (/promise/) and Privacy policy (/privacy/)** are separate, ordinary pages opened from the header and the footer. Each scrolls normally and ends with the footer. There is no progress bar or counter on them; the header marks the current page.
- Every address is prerendered with its full text, so /privacy/ is a permanent page with the whole policy in its HTML for Google Play.
- Without script, every page reads as an ordinary long page.

## Polish pass

- The header floats over the panels with a frosted, see-through background, so each panel runs edge to edge beneath it with no seam. Over the navy intro it turns light-on-dark. Logo and navigation share the content width (1280px) with the panels.
- Intro is a two-column grid: text on the left, and on the right five app screens of equal size standing in a receding row, fully in view, each with a soft floor shadow and a faint reflection. One cobalt glow sits behind the phones; the muddy corner gradient is gone.
- Scrollbars inside panels are thin and quiet (hidden on the intro), and the section pager is a clean pill clear of them.
- Secondary text on navy is lighter for contrast, headings are tighter, and sections have a steadier spacing rhythm.

## UX pass

- No dot or pill "stamps": the status line is plain small text, the dot pager is gone, the step numbers in How it works are plain type, and the note has an accent bar instead of a round badge.
- Where you are: a slim progress bar runs along the bottom of the header and fills as you move through the six panels, and on wide screens a counter beside the logo reads, for example, "02/06 How it works". The top navigation still marks the current page.
- Moving: one deliberate wheel gesture moves one panel. A gesture counts only after a clear push, trackpad momentum after it is ignored, panels can't change more than once every 0.9 seconds, and reaching the end of a long panel never carries straight on into the next one. Swipes must be clearly vertical; a held key moves only once. Every link to a panel, including the intro buttons, moves straight to it, and Back returns to the previous panel.
- Intro phones are sized from their column, so the whole row fits at every width, and the row now recedes to the right as intended.

## Landing page

- **Hero visual:** one large phone with the countdown home screen, the 72-tick ring around it filling tick by tick on arrival and turning very slowly, and two screens (scan and passkey list) fanned behind at smaller size and half opacity. The layers drift by different amounts with the pointer, and nothing leaves its square box, which is sized from the panel's height so it fits at 1366 × 768.
- **Headline:** balanced line breaks with no lone word, tighter tracking, and "your face" in light cobalt. The supporting sentence keeps to about 36 characters a line.
- **Actions:** How it works is the one primary button; Technical details is a quiet text link with an arrow. The Android and Loopax line is quiet meta text.
- **Facts strip:** Android 14 or later, Runs on your phone, 45-minute unlock window, No account, no ads, each with one short line from the prompt, divided by hairlines and no badges.
- **Note:** the face-scan warning sits under the facts as a calm callout with a cobalt edge.
- **Background:** one cobalt glow behind the phone over deep navy, with light grain.

## Placement pass

- Each panel's content sits in the middle of the frame (below the header) when it is shorter than the frame, and starts at the top and scrolls inside when it is taller.
- The Read the details cards are equal height, with identical padding and the "Read more →" link pinned to the bottom of each card.
- No focus ring or edge line on the panels themselves; focus rings stay on links and buttons.
- The footer, with the wordmark, is the end of the last panel (Privacy policy), and the wordmark is sized to fit fully at every width.
- The progress bar runs along a faint track on the header's bottom edge, as one piece with it.

## Inside the app panel

- The eyebrow, the big sliding title and its line sit centred in their own row above the phones, so nothing ever covers them. The title is sized to stay on one line.
- Five phones stand on one baseline (three on phones), sized from the space left on screen so the whole panel fits at 1366 × 768 and 1920 × 1080. The chosen one is only slightly larger, the others are full colour, and the outer pair fades a little.
- The counter and arrows sit centred under the row. The blurred wordmark behind this panel is gone.
- Titles are one or two words (Face scan, Unlock window, Sign in, Signed in, Paused, Passkeys, Settings, Consent), sized from the heading's own width so the whole word always shows on one line. Each title fades out before the next fades in, so quick clicks never leave a half-swapped or clipped title.

## Colour and navigation (current)

Livelier palette, keeping brand cobalt:

| Token | Value | Use |
|---|---|---|
| Cobalt | #1B45D6 | Brand, links (light) |
| Electric | #2F5BFF (hover #4F7BFF) | Active nav pill, buttons, story ring, progress bar start |
| Cyan | #22D3EE / soft #67E8F9 / ink #0E7490 | Highlight words on dark, hero ring, progress bar end, eyebrows (ink on light) |
| Green | #16A34A / bright #4ADE80 / ink #15803D | Story ring when the last step is reached, promise ticks, the landing note's edge |
| Accent gradient | Electric → Cyan | Progress bar, contents marker |

Panels now each have their own field: Home is a rich electric-to-indigo gradient with cyan and green light; How it works is a light blue-to-cyan tint (deep blue-teal in dark mode); Inside the app is deep saturated cobalt with a cyan glow under the phones. Separate pages have a blue-to-cyan tinted head. Phones are full colour throughout.

Nav bar: a solid frosted bar (deep navy over the Home panel) with the mark and name on the left; the current page sits on a filled electric-blue pill with white text, other links brighten on hover; the section counter is smaller and quieter. Below 768px a Menu button opens a sheet with the four pages (Escape closes it).

Contrast (AA): white on electric 5.2:1, white on the Inside panel 8.6:1, light text #DBE6FF on it 6.5:1+, cyan #67E8F9 on navy 11:1, cyan ink on light tints 4.9:1, green ink on white 5:1.

## Logo

The FaceKey logo is the outline mark alone: a rounded-square face with two upright eyes and a gentle smile, with no tile behind it. It is redrawn as SVG from the original PNG (kept at public/logo/facekey-logo-original.png). On the site (nav bar, mobile menu, footer) it is white on dark and blue surfaces and cobalt #1B45D6 on light ones. The browser tab icons are the cobalt outline on a transparent background (light blue in dark browser themes). The home-screen app icons keep the cobalt tile, because a transparent icon shows on a black or random background there.

| File | Use |
|---|---|
| public/favicon.svg | Outline mark, cobalt (light blue in dark themes), transparent |
| public/logo/facekey-logo.svg | Cobalt tile with white mark, for app icons |
| public/logo/facekey-mark-white.svg | Mark alone in white, for dark backgrounds |
| public/logo/facekey-mark-cobalt.svg | Mark alone in cobalt, for light backgrounds |
| public/favicon-16.png, favicon-32.png | Browser tab icons: cobalt outline, transparent |
| public/apple-touch-icon.png | 180 px cobalt tile, for iOS home screens (kept as a tile) |
| public/icon-192.png, icon-512.png | App icon sizes (kept as a tile) |

## Motion

Only the intro phones bob on their own; everything else moves with scrolling or a press. It stops for reduced-motion settings, when off screen, and with the Pause motion button.

## Inside the app layout (fix)

The panel is one column the height of the screen: heading, phone row, then counter and arrows. The heading block is full width (max 56rem) and centred; its title is sized from the screen with `clamp(1.75rem, min(0.5rem + 6.5vw, 10vh), 5.5rem)` and never wraps, and the caption wraps within 40rem. The phone row takes whatever height is left (minimum 200px, 240px on phones), so the counter and arrows always stay on screen. An earlier rule sized the title from the heading's own width, which made the heading shrink to nothing; it is removed.

## Glass nav bar

The nav is a floating rounded bar (radius 20px, 18px on phones), inset from the top and sides, with the header around it left clear so the panel colours show through. Glass: `backdrop-filter: blur(18px) saturate(160%)` with the `-webkit-` prefix, a 1px white border at low opacity, a bright inset top highlight and a soft drop shadow.

- **Light glass** (How it works and the separate pages): white at 58 to 72% with navy text. In dark mode it becomes dark glass (deep navy at about 60%) with light text.
- **Dark glass** (Home and Inside the app): white at 6 to 14% over a navy tint at 38%, with white text. The tint keeps white links above 4.5:1 even over the brightest blue (about 7:1 over #2F5BFF, 8.8:1 over #1640D8).
- **Active link:** the electric-blue pill with white text on light glass (5.2:1); a white pill with #0B1F7A text on dark glass.
- **Progress bar:** a 2px line along the inside of the bar's bottom edge, inset 20px, on a faint track. Home only.
- **Menu sheet** (under 768px): the same glass at higher opacity (78 to 90%) so its links stay readable over anything.
- **Fallback:** where the browser can't blur, the bar and sheet are solid: white, #0E1A52 over blue panels, #10162E in dark mode.
