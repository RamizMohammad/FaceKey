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
    return () => window.removeEventListener("hashchange", fromHash);
  }, []);

  // Wheel, swipe and keys move panels without adding history entries.
  const goTo = useCallback((k: number) => {
    setIndex(k);
    window.history.replaceState(null, "", `#${PANELS[k].id}`);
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
        <Header current={PANELS[index].page} tone={PANELS[index].id === "home" ? "dark" : "auto"} />
        <main id="main" className="shell-main">
          <Deck index={index} onChange={goTo} panels={panels} />
        </main>
      </div>
    </MotionConfig>
  );
}
