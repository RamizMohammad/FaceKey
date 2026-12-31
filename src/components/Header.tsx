import { useEffect, useRef, useState } from "react";
import { motion } from "motion/react";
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
 * Dock-style navigation: the four pages sit in one raised tray. A soft pill
 * rests under the current page and glides to whichever link the pointer or
 * keyboard focus is on, and the link under the pointer swells slightly.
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
  const [hover, setHover] = useState<RouteKey | null>(null);
  const target = hover ?? current;
  const ref = useRef<HTMLElement>(null);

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
        <nav className="dock" aria-label="Main" onPointerLeave={() => setHover(null)}>
          <ul>
            {routes.map((r) => (
              <li key={r.key}>
                <motion.a
                  href={r.key === "home" ? "/#home" : r.path}
                  aria-current={r.key === current ? "page" : undefined}
                  className={r.key === target ? "is-target" : undefined}
                  onPointerEnter={() => setHover(r.key)}
                  onFocus={() => setHover(r.key)}
                  onBlur={() => setHover(null)}
                  whileHover={{ scale: 1.06 }}
                  whileTap={{ scale: 0.94 }}
                  transition={{ type: "spring", stiffness: 420, damping: 24 }}
                >
                  {r.key === target && (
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
      </div>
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
