import { MotionConfig } from "motion/react";
import { Header } from "./components/Header";
import { Footer } from "./components/Footer";
import { Home } from "./pages/Home";
import { Technical } from "./pages/Technical";
import { PromisePage } from "./pages/Promise";
import { Privacy } from "./pages/Privacy";
import type { Route } from "./lib/routes";

const PAGES = {
  home: Home,
  technical: Technical,
  promise: PromisePage,
  privacy: Privacy,
} as const;

export function App({ route }: { route: Route }) {
  const Page = PAGES[route.key];
  return (
    <MotionConfig reducedMotion="user">
      <a className="skip" href="#main">
        Skip to content
      </a>
      <Header current={route.key} />
      <main id="main">
        <Page />
      </main>
      <Footer />
    </MotionConfig>
  );
}
