import { useState, type KeyboardEvent } from "react";
import { AnimatePresence, motion } from "motion/react";
import { Screen } from "./Device";

/*
 * Carousel of app screens: five phones on one baseline, the chosen one in the
 * centre, slightly larger, on a soft glow, and a big title swaps by sliding up.
 * Titles and lines come from the app walkthrough.
 */
const ITEMS: { name: string; title: string; text: string; dark?: string }[] = [
  { name: "scan-circle", title: "Face scan", text: "Look straight, then move your head once around in a circle." },
  { name: "home", title: "Unlock window", text: "Home shows how many minutes of face unlock are left. Lock now ends it at once." },
  { name: "signin-circle", title: "Sign in", text: "Signing in uses the same slow circle, and the site’s name is shown at the top." },
  { name: "signin-done", title: "Signed in", text: "A green ring means your face matched, and FaceKey takes you back to the site." },
  { name: "paused", title: "Paused", text: "After three missed tries, face unlock pauses until you use your fingerprint or PIN." },
  { name: "passkeys", title: "Passkeys", text: "Every passkey on the phone, with the site it belongs to and when it was last used." },
  { name: "settings-light", title: "Settings", text: "Face unlock, theme and app settings, including Delete face data.", dark: "settings-dark" },
  { name: "consent", title: "Consent", text: "FaceKey asks for your agreement before the first face scan." },
];

const spring = { type: "spring" as const, stiffness: 170, damping: 24, mass: 0.9 };

export function ScreenCarousel() {
  const [index, setIndex] = useState(0);
  const n = ITEMS.length;
  const go = (d: number) => setIndex((i) => (i + d + n) % n);
  const current = ITEMS[index];

  const onKey = (e: KeyboardEvent<HTMLDivElement>) => {
    if (e.key === "ArrowRight") { e.preventDefault(); go(1); }
    if (e.key === "ArrowLeft") { e.preventDefault(); go(-1); }
  };

  return (
    <section className="carousel" aria-labelledby="carousel-label">
      <div className="wrap carousel-head">
        <h2 className="eyebrow" id="carousel-label">Inside the app</h2>
        <div className="carousel-title" aria-live="polite" aria-atomic="true">
          <AnimatePresence mode="wait" initial={false}>
            <motion.p
              key={current.title}
              className="carousel-title-text"
              initial={{ y: "60%", opacity: 0 }}
              animate={{ y: "0%", opacity: 1 }}
              exit={{ y: "-60%", opacity: 0 }}
              transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
            >
              {current.title}
            </motion.p>
          </AnimatePresence>
        </div>
        <AnimatePresence mode="wait" initial={false}>
          <motion.p
            key={current.name}
            className="carousel-text"
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -8 }}
            transition={{ duration: 0.2 }}
          >
            {current.text}
          </motion.p>
        </AnimatePresence>
      </div>

      <div
        className="carousel-stage"
        role="group"
        aria-roledescription="carousel"
        aria-label="App screens. Use the left and right arrow keys to move."
        tabIndex={0}
        onKeyDown={onKey}
      >
        {ITEMS.map((item, k) => {
          let off = k - index;
          if (off > n / 2) off -= n;
          if (off < -n / 2) off += n;
          const isCurrent = off === 0;
          const far = Math.abs(off);
          return (
            <motion.button
              type="button"
              key={item.name}
              className={isCurrent ? "carousel-item is-current" : "carousel-item"}
              data-far={Math.min(far, 3)}
              aria-label={`Show ${item.title}`}
              aria-current={isCurrent ? "true" : undefined}
              tabIndex={-1}
              onClick={() => setIndex(k)}
              animate={{
                x: `${off * 112}%`,
                y: "0%",
                scale: isCurrent ? 1.06 : far === 1 ? 0.92 : 0.84,
                opacity: far > 2 ? 0 : far === 2 ? 0.8 : 1,
                zIndex: 10 - far,
              }}
              transition={spring}
            >
              <span className="device">
                <Screen name={item.name} darkVariant={item.dark} eager={far <= 2} />
              </span>
            </motion.button>
          );
        })}
      </div>

      <div className="wrap carousel-controls">
        <span className="carousel-count" aria-hidden="true">
          {String(index + 1).padStart(2, "0")} / {String(n).padStart(2, "0")}
        </span>
        <div className="carousel-buttons">
          <motion.button type="button" className="round-btn" onClick={() => go(-1)} aria-label="Previous screen" whileTap={{ scale: 0.9 }}>
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
          </motion.button>
          <motion.button type="button" className="round-btn is-primary" onClick={() => go(1)} aria-label="Next screen" whileTap={{ scale: 0.9 }}>
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 5l7 7-7 7" /></svg>
          </motion.button>
        </div>
      </div>
    </section>
  );
}
