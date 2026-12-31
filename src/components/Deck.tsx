import { useEffect, useMemo, useRef, useState, type ReactNode, type RefObject } from "react";
import { motion } from "motion/react";
import { PANELS } from "../lib/panels";
import { PanelContext } from "../lib/panelContext";
import { useReducedMotionPref } from "../lib/useReducedMotionPref";

/*
 * The one-page shell. The page itself never scrolls: panels sit on top of
 * each other in a fixed frame, and only the current one is shown. A panel
 * that is taller than the frame scrolls inside its own area. When that area
 * reaches its top or bottom, the next wheel turn, swipe or key press moves to
 * the panel before or after, with a short slide.
 *
 * Without script, the panels simply stack as one long page.
 */

type Props = {
  index: number;
  onChange: (next: number) => void;
  panels: Record<string, ReactNode>;
};

const EDGE = 2;
const WHEEL_THRESHOLD = 60;
const LOCK_MS = 850;
const SWIPE_PX = 60;

function atEdge(el: HTMLElement | null, dir: 1 | -1): boolean {
  if (!el) return true;
  if (dir > 0) return el.scrollTop + el.clientHeight >= el.scrollHeight - EDGE;
  return el.scrollTop <= EDGE;
}

function Panel({
  id,
  label,
  offset,
  mounted,
  scroller,
  children,
}: {
  id: string;
  label: string;
  offset: number;
  mounted: boolean;
  scroller: RefObject<HTMLDivElement | null>;
  children: ReactNode;
}) {
  const active = offset === 0;
  const hidden = mounted && !active;
  const ctx = useMemo(() => ({ scroller, active }), [scroller, active]);
  const reduced = useReducedMotionPref();
  return (
    <motion.section
      className="deck-panel"
      id={id}
      data-panel={id}
      aria-label={label}
      aria-hidden={hidden ? true : undefined}
      inert={hidden}
      initial={false}
      animate={
        active
          ? { y: "0%", opacity: 1, scale: 1, filter: "blur(0px)" }
          : { y: offset < 0 ? "-10%" : "10%", opacity: 0, scale: 0.96, filter: "blur(6px)" }
      }
      transition={reduced ? { duration: 0 } : { type: "spring", stiffness: 150, damping: 26, mass: 0.9 }}
      style={{ zIndex: active ? 2 : 1, pointerEvents: active ? "auto" : "none" }}
    >
      <div className="panel-scroll" ref={scroller} tabIndex={-1}>
        <PanelContext.Provider value={ctx}>{children}</PanelContext.Provider>
      </div>
    </motion.section>
  );
}

export function Deck({ index, onChange, panels }: Props) {
  const deckRef = useRef<HTMLDivElement>(null);
  const r0 = useRef<HTMLDivElement>(null);
  const r1 = useRef<HTMLDivElement>(null);
  const r2 = useRef<HTMLDivElement>(null);
  const r3 = useRef<HTMLDivElement>(null);
  const r4 = useRef<HTMLDivElement>(null);
  const r5 = useRef<HTMLDivElement>(null);
  const scrollers = [r0, r1, r2, r3, r4, r5];
  const [mounted, setMounted] = useState(false);
  const indexRef = useRef(index);
  indexRef.current = index;

  useEffect(() => setMounted(true), []);

  // Keep the frame height in a CSS variable, for pinned scenes inside panels.
  useEffect(() => {
    const deck = deckRef.current;
    if (!deck) return;
    const set = () => document.documentElement.style.setProperty("--deck-h", `${deck.clientHeight}px`);
    set();
    const ro = new ResizeObserver(set);
    ro.observe(deck);
    return () => ro.disconnect();
  }, []);

  // Wheel, touch and keys.
  useEffect(() => {
    const deck = deckRef.current;
    if (!deck) return;
    let locked = false;
    let acc = 0;
    let lockTimer = 0;

    const step = (dir: 1 | -1) => {
      const next = indexRef.current + dir;
      if (next < 0 || next >= PANELS.length) return;
      locked = true;
      acc = 0;
      onChange(next);
      window.clearTimeout(lockTimer);
      lockTimer = window.setTimeout(() => { locked = false; }, LOCK_MS);
    };
    const current = () => scrollers[indexRef.current].current;

    const onWheel = (e: WheelEvent) => {
      if (Math.abs(e.deltaY) < Math.abs(e.deltaX)) return;
      const dir: 1 | -1 = e.deltaY > 0 ? 1 : -1;
      if (!atEdge(current(), dir)) { acc = 0; return; }
      e.preventDefault();
      if (locked) return;
      acc += e.deltaY;
      if (Math.abs(acc) >= WHEEL_THRESHOLD) step(dir);
    };

    let startY = 0, startTop = false, startBottom = false, tracking = false;
    const onTouchStart = (e: TouchEvent) => {
      if (e.touches.length !== 1) { tracking = false; return; }
      tracking = true;
      startY = e.touches[0].clientY;
      startTop = atEdge(current(), -1);
      startBottom = atEdge(current(), 1);
    };
    const onTouchEnd = (e: TouchEvent) => {
      if (!tracking || locked) return;
      tracking = false;
      const dy = startY - e.changedTouches[0].clientY;
      if (dy > SWIPE_PX && startBottom && atEdge(current(), 1)) step(1);
      else if (dy < -SWIPE_PX && startTop && atEdge(current(), -1)) step(-1);
    };

    const onKey = (e: KeyboardEvent) => {
      if (e.defaultPrevented || e.altKey || e.ctrlKey || e.metaKey) return;
      const t = e.target as HTMLElement | null;
      if (t && (t.closest("input, textarea, select, [contenteditable='true']") || t.closest(".carousel-stage"))) return;
      let dir: 1 | -1 | 0 = 0;
      if (e.key === "PageDown" || e.key === "ArrowDown") dir = 1;
      if (e.key === "PageUp" || e.key === "ArrowUp") dir = -1;
      if (!dir) return;
      if (!atEdge(current(), dir)) return;
      e.preventDefault();
      if (!locked) step(dir);
    };

    deck.addEventListener("wheel", onWheel, { passive: false });
    deck.addEventListener("touchstart", onTouchStart, { passive: true });
    deck.addEventListener("touchend", onTouchEnd, { passive: true });
    window.addEventListener("keydown", onKey);
    return () => {
      deck.removeEventListener("wheel", onWheel);
      deck.removeEventListener("touchstart", onTouchStart);
      deck.removeEventListener("touchend", onTouchEnd);
      window.removeEventListener("keydown", onKey);
      window.clearTimeout(lockTimer);
    };
    // The scroller refs never change, so only onChange is a dependency.
  }, [onChange]);

  return (
    <div className="deck" ref={deckRef}>
      {PANELS.map((p, k) => (
        <Panel key={p.id} id={p.id} label={p.label} offset={k - index} mounted={mounted} scroller={scrollers[k]}>
          {panels[p.id]}
        </Panel>
      ))}

      <nav className="pager" aria-label="Sections">
        <ol>
          {PANELS.map((p, k) => (
            <li key={p.id}>
              <a href={`#${p.id}`} aria-current={k === index ? "true" : undefined} aria-label={p.label}>
                <span className="pager-dot" aria-hidden="true" />
                <span className="pager-label" aria-hidden="true">{p.label}</span>
              </a>
            </li>
          ))}
        </ol>
      </nav>
    </div>
  );
}
