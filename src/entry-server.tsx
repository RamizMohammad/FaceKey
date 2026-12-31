import { StrictMode } from "react";
import { renderToString } from "react-dom/server";
import { App } from "./App";
import { findRoute, routes } from "./lib/routes";

export { routes };

const esc = (s: string) =>
  s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");

/** Renders one page to HTML, plus its title and description tags. */
export function render(path: string): { html: string; head: string } {
  const route = findRoute(path);
  const html = renderToString(
    <StrictMode>
      <App route={route} />
    </StrictMode>,
  );
  const head = `<title>${esc(route.title)}</title>\n    <meta name="description" content="${esc(route.description)}" />`;
  return { html, head };
}
