import { useEffect, useRef, useState } from "react";
import { AnimatePresence, motion } from "motion/react";
import { routes, type RouteKey } from "../lib/routes";
import { flatRing } from "../lib/ring";

const MARK = flatRing(112, 160);

export function Mark() {
  return (
    <svg viewBox="0 0 340 340" strokeWidth={16} strokeLinecap="round" aria-hidden="true" focusable="false">
      {MARK.map((t, i) => (
        <line key={i} className={t.on ? "on" : "off"} x1={t.x1} y1={t.y1} x2={t.x2} y2={t.y2} />
      ))}
    </svg>
  );
}

/*
 * Navigation bar: a solid, frosted bar with the FaceKey mark on the left and
 * the four pages on the right. The current page sits on a filled cobalt pill;
 * other links light up on hover. Below 768px the links move into a menu sheet
 * opened by a menu button.
 */
type HeaderProps = {
  current: RouteKey;
  tone?: "auto" | "dark";
  /** Which panel is showing, counted from 0, and how many there are. */
  position?: number;
  total?: number;
  sectionLabel?: string;
};

export function Header({ current, tone = "auto", position, total, sectionLabel }: HeaderProps) {
  const ref = useRef<HTMLElement>(null);
  const [open, setOpen] = useState(false);
  const buttonRef = useRef<HTMLButtonElement>(null);

  // Panels run under the header; they read its height from --header-h.
  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    const set = () => document.documentElement.style.setProperty("--header-h", `${el.offsetHeight}px`);
    set();
    const ro = new ResizeObserver(set);
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  // The menu sheet closes with Escape, and focus goes back to the button.
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") { setOpen(false); buttonRef.current?.focus(); }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open]);

  const hrefFor = (key: RouteKey, path: string) => (key === "home" ? "/#home" : path);

  return (
    <header className={tone === "dark" ? "site-header on-dark" : "site-header"} ref={ref}>
      <div className="wrap header-row">
        <div className="brand-group">
          <a className="brand" href="/#home">
            <Mark />
            <span>FaceKey</span>
          </a>
          {position !== undefined && total !== undefined && (
            <p className="section-counter" aria-live="polite">
              <span className="section-counter-num">
                {String(position + 1).padStart(2, "0")}/{String(total).padStart(2, "0")}
              </span>
              <span className="section-counter-label">{sectionLabel}</span>
            </p>
          )}
        </div>

        <nav className="dock" aria-label="Main">
          <ul>
            {routes.map((r) => (
              <li key={r.key}>
                <motion.a
                  href={hrefFor(r.key, r.path)}
                  aria-current={r.key === current ? "page" : undefined}
                  whileTap={{ scale: 0.96 }}
                  transition={{ type: "spring", stiffness: 420, damping: 24 }}
                >
                  {r.key === current && (
                    <motion.span
                      className="dock-pill"
                      layoutId="dock-pill"
                      transition={{ type: "spring", stiffness: 420, damping: 34 }}
                      aria-hidden="true"
                    />
                  )}
                  <span className="dock-label">{r.label}</span>
                </motion.a>
              </li>
            ))}
          </ul>
        </nav>

        <button
          ref={buttonRef}
          type="button"
          className="menu-btn"
          aria-expanded={open}
          aria-controls="menu-sheet"
          onClick={() => setOpen((o) => !o)}
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            {open ? <path d="M6 6l12 12M18 6L6 18" /> : <path d="M4 7h16M4 12h16M4 17h16" />}
          </svg>
          <span>{open ? "Close" : "Menu"}</span>
        </button>
      </div>

      <AnimatePresence>
        {open && (
          <motion.nav
            id="menu-sheet"
            className="menu-sheet"
            aria-label="Main"
            initial={{ opacity: 0, y: -8 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -8 }}
            transition={{ duration: 0.18 }}
          >
            <ul>
              {routes.map((r) => (
                <li key={r.key}>
                  <a
                    href={hrefFor(r.key, r.path)}
                    aria-current={r.key === current ? "page" : undefined}
                    onClick={() => setOpen(false)}
                  >
                    {r.label}
                  </a>
                </li>
              ))}
            </ul>
          </motion.nav>
        )}
      </AnimatePresence>

      {position !== undefined && total !== undefined && (
        <motion.span
          className="section-progress"
          aria-hidden="true"
          initial={false}
          animate={{ scaleX: (position + 1) / total }}
          transition={{ type: "spring", stiffness: 140, damping: 24 }}
        />
      )}
    </header>
  );
}
