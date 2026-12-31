# FaceKey website

The information site for FaceKey, built with Vite, React, TypeScript, Tailwind CSS v4 and Motion. The home page is three full-screen panels (Home, How it works, Inside the app) that move while the page itself never scrolls, followed by the footer; `#home`, `#how` and `#inside` open a panel directly. Technical details, Our promise and Privacy policy are separate, ordinary pages. Each address below is prerendered to its own static HTML file holding the full text, so the site works on any static host and `/privacy/` is a real page for Google Play.

No cookies, analytics, embeds or requests to other servers: fonts, app screens and scripts are all served from the site itself.

## Build

Needs Node 20 or later.

```
npm install
npm run build
```

`npm run build` type-checks, builds the browser bundle, builds a server bundle, and runs `scripts/prerender.mjs`, which writes one HTML file per page:

| Address | File in `dist/` |
|---|---|
| `/` | `index.html` |
| `/technical/` | `technical/index.html` |
| `/promise/` | `promise/index.html` |
| `/privacy/` | `privacy/index.html` |

To work on it locally, run `npm run dev`. To look at the finished build, run `npm run preview`.

## Deploy

Upload the contents of `dist/` to any static host (Vercel, Netlify, Cloudflare Pages, GitHub Pages, or nginx on your own server). The site expects to be served from the root of its domain, because links and assets start with `/`.

For nginx, point the root at `dist/` and keep the default `index.html` handling; `/privacy` will redirect to `/privacy/`.

## Still to fill in

- `[DATE]`: the privacy policy's effective date (`src/pages/Privacy.tsx`).
- `[CONTACT EMAIL]`: in the privacy policy's Contact section and in the footer (`src/components/Footer.tsx`).

## Layout

- `src/pages/`: the four pages. The words come from the site prompt.
- `src/components/Deck.tsx`: the home page's panel frame: panels and wheel, swipe and key handling.
- `src/components/DocView.tsx`: the scroll area for the separate pages.
- `src/lib/panels.ts`: the home page's panel order and names.
- `src/components/`: header with the dock navigation, footer with the wordmark, moving heading, intro row of screens, pinned How it works story, screen carousel, phone frames, reveal on scroll, contents list, tables.
- `src/lib/routes.ts`: page addresses, titles and descriptions.
- `src/styles/site.css`: Tailwind import, design tokens and all styles, including dark mode and the tactile layer.
- `public/`: fonts (with their SIL Open Font License files), app screens cropped from the walkthrough, favicon.
- `DESIGN.md`: design direction.

## Packages

Runtime: `react`, `react-dom`, `motion`.
Build only: `vite`, `@vitejs/plugin-react`, `typescript`, `tailwindcss`, `@tailwindcss/vite`, `@types/react`, `@types/react-dom`, `@types/node`.
