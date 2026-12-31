import { Fragment, useEffect, useMemo, useRef, useState, type CSSProperties } from "react";
import { motion, useMotionValue, useSpring, type MotionValue } from "motion/react";
import { useFinePointer, useReducedMotionPref } from "../lib/useReducedMotionPref";

/*
 * Home heading. Letters rise into place one after another when the page opens
 * (CSS, so the prerendered text is never stuck hidden), then lean toward the
 * pointer as it passes, like iron filings near a magnet. Screen readers get the
 * plain sentence; the letter spans are hidden from them.
 */

function Letter({ ch, index, pointer, enabled }: {
  ch: string; index: number; pointer: { x: MotionValue<number>; y: MotionValue<number> }; enabled: boolean;
}) {
  const ref = useRef<HTMLSpanElement>(null);
  const dx = useMotionValue(0);
  const dy = useMotionValue(0);
  const x = useSpring(dx, { stiffness: 260, damping: 16, mass: 0.4 });
  const y = useSpring(dy, { stiffness: 260, damping: 16, mass: 0.4 });

  useEffect(() => {
    if (!enabled) { dx.set(0); dy.set(0); return; }
    const update = () => {
      const el = ref.current;
      if (!el) return;
      const px = pointer.x.get(), py = pointer.y.get();
      if (!Number.isFinite(px)) { dx.set(0); dy.set(0); return; }
      const r = el.getBoundingClientRect();
      const cx = r.left + r.width / 2, cy = r.top + r.height / 2;
      const ddx = px - cx, ddy = py - cy;
      const dist = Math.hypot(ddx, ddy);
      const reach = 120;
      if (dist > reach) { dx.set(0); dy.set(0); return; }
      const pull = (1 - dist / reach) * 0.35;
      dx.set(ddx * pull);
      dy.set(ddy * pull);
    };
    const u1 = pointer.x.on("change", update);
    const u2 = pointer.y.on("change", update);
    return () => { u1(); u2(); };
  }, [enabled, pointer, dx, dy]);

  return (
    <span className="kinetic-letter" style={{ "--i": index } as CSSProperties}>
      <motion.span ref={ref} className="kinetic-magnet" style={{ x, y }}>
        {ch}
      </motion.span>
    </span>
  );
}

export function KineticHeading({ text, id, highlight = [] }: { text: string; id?: string; highlight?: number[] }) {
  const reduced = useReducedMotionPref();
  const fine = useFinePointer();
  const [mounted, setMounted] = useState(false);
  useEffect(() => setMounted(true), []);
  const enabled = mounted && fine && !reduced;

  const px = useMotionValue(Number.NaN);
  const py = useMotionValue(Number.NaN);
  const pointer = useMemo(() => ({ x: px, y: py }), [px, py]);

  let i = 0;
  const words = text.split(" ");

  return (
    <h1
      id={id}
      className="kinetic"
      aria-label={text}
      onPointerMove={(e) => { if (enabled) { px.set(e.clientX); py.set(e.clientY); } }}
      onPointerLeave={() => { px.set(Number.NaN); py.set(Number.NaN); }}
    >
      {words.map((w, wi) => (
        <Fragment key={wi}>
          <span className={highlight.includes(wi) ? "kinetic-word is-highlight" : "kinetic-word"} aria-hidden="true">
            {Array.from(w).map((ch) => {
              const n = i++;
              return <Letter key={n} ch={ch} index={n} pointer={pointer} enabled={enabled} />;
            })}
          </span>
          {wi < words.length - 1 ? " " : null}
        </Fragment>
      ))}
    </h1>
  );
}
