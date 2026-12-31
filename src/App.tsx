import { useCallback, useEffect, useRef, useState } from "react";
import { MotionConfig } from "motion/react";
import { Header } from "./components/Header";
import { Footer } from "./components/Footer";
import { Deck } from "./components/Deck";
import { DocView } from "./components/DocView";
import { IntroPanel, HowPanel, InsidePanel } from "./pages/Home";
import { Technical } from "./pages/Technical";
import { PromisePage } from "./pages/Promise";
import { Privacy } from "./pages/Privacy";
import { PANELS, panelIndexForHash } from "./lib/panels";
import { routes, type Route } from "./lib/routes";

/*
 * The home page (/) is three full-screen panels in a fixed frame: Home, How it
 * works, Inside the app, then the footer. #home, #how and #inside link straight
 * to a panel. Technical details (/technical/), Our promise (/promise/) and
 * Privacy policy (/privacy/) are separate, ordinary pages, each prerendered
 * with its full text and ending with the footer.
 */
export function App({ route }: { route: Route }) {
  const isHome = route.key === "home";
  return (
    <MotionConfig reducedMotion="user">
      <div className={isHome ? "shell is-deck" : "shell is-doc"}>
        <a className="skip" href="#main">
          Skip to content
        </a>
        {isHome ? <HomeDeck /> : <DocPage route={route} />}
      </div>
    </MotionConfig>
  );
}

function DocPage({ route }: { route: Route }) {
  const page =
    route.key === "technical" ? <Technical /> : route.key === "promise" ? <PromisePage /> : <Privacy />;
  return (
    <>
      <Header current={route.key} />
      <main id="main" className="shell-main">
        <DocView>
          {page}
          <Footer />
        </DocView>
      </main>
    </>
  );
}

function HomeDeck() {
  const [index, setIndex] = useState(0);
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

  // Links to a panel (#home, #how, #inside) move straight to it and add a
  // history entry, so Back returns to the previous panel.
  useEffect(() => {
    const onClick = (e: MouseEvent) => {
      if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
      const a = (e.target as HTMLElement | null)?.closest("a");
      const href = a?.getAttribute("href");
      if (!href) return;
      const hash = href.startsWith("/#") ? href.slice(1) : href;
      if (!hash.startsWith("#")) return;
      const k = panelIndexForHash(hash);
      if (k < 0) return;
      e.preventDefault();
      setIndex(k);
      if (window.location.hash !== hash) window.history.pushState(null, "", hash);
    };
    document.addEventListener("click", onClick);
    return () => document.removeEventListener("click", onClick);
  }, []);

  // Move focus into the new panel, so keyboard and screen reader users land in it.
  useEffect(() => {
    if (first.current) { first.current = false; return; }
    const el = document.querySelector<HTMLElement>(`[data-panel="${PANELS[index].id}"] .panel-scroll`);
    el?.focus({ preventScroll: true });
    document.title = index === 0 ? routes[0].title : `${PANELS[index].label} · FaceKey`;
  }, [index]);

  const panels = {
    home: <IntroPanel />,
    how: <HowPanel />,
    inside: (
      <>
        <InsidePanel />
        <Footer />
      </>
    ),
  };

  return (
    <>
      <Header
        current="home"
        tone={index === 0 || index === 2 ? "dark" : "auto"}
        position={index}
        total={PANELS.length}
        sectionLabel={PANELS[index].label}
      />
      <main id="main" className="shell-main">
        <Deck index={index} onChange={goTo} panels={panels} />
      </main>
    </>
  );
}
