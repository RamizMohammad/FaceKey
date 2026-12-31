import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

// The site is served from the root of its domain, so asset and page links
// start with "/". Each page is prerendered to its own index.html by
// scripts/prerender.mjs, so /privacy/ is a real file for Google Play.
export default defineConfig({
  base: "/",
  plugins: [react(), tailwindcss()],
  build: {
    outDir: "dist",
    emptyOutDir: true,
  },
});
