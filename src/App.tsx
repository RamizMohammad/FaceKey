import { useCallback, useEffect, useRef, useState } from "react";
import { MotionConfig } from "motion/react";
import { Header } from "./components/Header";
import { Footer } from "./components/Footer";
import { Deck } from "./components/Deck";
import { IntroPanel, HowPanel, InsidePanel } from "./pages/Home";
import { Technical } from "./pages/Technical";
import { PromisePage } from "./pages/Promise";
import { Privacy } from "./pages/Privacy";
import { PANELS, panelIndexForHash, panelIndexForRoute } from "./lib/panels";
import { routes, type Route } from "./lib/routes";

/*
 * One page: every section of the site is a panel in a fixed frame. Each
 * prerendered address (/, /technical/, /promise/, /privacy/) opens the same
 * page at its own panel, and #home, #how, #inside, #technical, #promise and
 * #privacy link straight to a panel.
 */
export function App({ route }: { route: Route }) {
  const [index, setIndex] = useState(() => panelIndexForRoute(route.key));
  const first = useRef(true);

  // Follow the address: on load and whenever a link changes the hash.
  useEffect(() => {
    const fromHash = () => {
      const k = panelIndexForHash(window.location.hash);
      if (k >= 0) setIndex(k);
      // The frame never scrolls; undo any jump the browser made to the anchor.
      window.scrollTo(0, 0);
    };
    fromHash();
    window.addEventListener("hashchange", fromHash);
    window.addEventListener("popstate", fromHash);
    return () => {
      window.removeEventListener("hashchange", fromHash);
      window.removeEventListener("popstate", fromHash);
    };
  }, []);

  // Wheel, swipe and keys move panels without adding history entries.
  const goTo = useCallback((k: number) => {
    setIndex(k);
    window.history.replaceState(null, "", `#${PANELS[k].id}`);
  }, []);

  // Links to a panel (#home, #how, #technical...) move straight to it and add a
  // history entry, so Back returns to the previous panel. The browser's own jump
  // to the anchor is skipped, because the frame itself never scrolls.
  useEffect(() => {
    const onClick = (e: MouseEvent) => {
      if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
      const a = (e.target as HTMLElement | null)?.closest("a");
      const href = a?.getAttribute("href");
      if (!href || !href.startsWith("#")) return;
      const k = panelIndexForHash(href);
      if (k < 0) return;
      e.preventDefault();
      setIndex(k);
      if (window.location.hash !== href) window.history.pushState(null, "", href);
    };
    document.addEventListener("click", onClick);
    return () => document.removeEventListener("click", onClick);
  }, []);

  // Move focus to the new panel, so keyboard and screen reader users land in it.
  useEffect(() => {
    if (first.current) { first.current = false; return; }
    const el = document.querySelector<HTMLElement>(`[data-panel="${PANELS[index].id}"] .panel-scroll`);
    el?.focus({ preventScroll: true });
    document.title = PANELS[index].id === "home" ? routes[0].title : `${PANELS[index].label} · FaceKey`;
  }, [index]);

  const panels = {
    home: <IntroPanel />,
    how: (
      <>
        <HowPanel />
        <Footer />
      </>
    ),
    inside: <InsidePanel />,
    technical: (
      <>
        <Technical />
        <Footer />
      </>
    ),
    promise: (
      <>
        <PromisePage />
        <Footer />
      </>
    ),
    privacy: (
      <>
        <Privacy />
        <Footer />
      </>
    ),
  };

  return (
    <MotionConfig reducedMotion="user">
      <div className="shell">
        <a className="skip" href="#main">
          Skip to content
        </a>
        <Header
          current={PANELS[index].page}
          tone={PANELS[index].id === "home" ? "dark" : "auto"}
          position={index}
          total={PANELS.length}
          sectionLabel={PANELS[index].label}
        />
        <main id="main" className="shell-main">
          <Deck index={index} onChange={goTo} panels={panels} />
        </main>
      </div>
    </MotionConfig>
  );
}
