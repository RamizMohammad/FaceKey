# FaceKey website

A small static information site for FaceKey: plain HTML and CSS, one small script for the moving ring on Home, fonts and app screens served from the site itself. No cookies, analytics, embeds or requests to other servers. Design notes: `DESIGN.md`.

## Pages

| Address | File |
|---|---|
| `/` | `index.html` |
| `/technical/` | `technical/index.html` |
| `/promise/` | `promise/index.html` |
| `/privacy/` | `privacy/index.html` (the permanent address for Google Play) |

Links between pages are relative, so the site works from any folder on any static host. Opening the files straight from disk works too, though folder links then show the folder rather than its `index.html`; a local static server shows it as a host would.

## Still to fill in

- `[DATE]`: the privacy policy's effective date (`privacy/index.html`).
- `[CONTACT EMAIL]`: in the privacy policy's Contact section and in the footer of all four pages.

## Files

- `assets/css/site.css`: all styles, including dark mode.
- `assets/js/ring.js`: turns the 72-tick ring slowly in 3D around the phone in the hero. Without JavaScript, or when the device asks for reduced motion, the flat ring stays. A Pause motion button stops it.
- `assets/screens/`: app screens cropped from the walkthrough.
- `assets/fonts/`: Inter and Inter Tight, subset to Latin, with their SIL Open Font License files.
- `assets/favicon.svg`: the tick ring.
