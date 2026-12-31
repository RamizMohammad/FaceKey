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

## Motion

Only the hero ring moves on its own. It stops for reduced-motion settings, when off screen, and with the Pause motion button.
