import { useEffect, useRef, useState, type ReactNode } from "react";
import { motion, useInView } from "motion/react";
import { useReducedMotionPref } from "../lib/useReducedMotionPref";
import { usePanel } from "../lib/panelContext";

/*
 * Lifts a block into place as it scrolls into view inside its panel. The
 * prerendered page shows everything; only blocks that start below the visible
 * part of the panel are hidden after load and then revealed, so nothing
 * flickers and nothing stays hidden without script.
 */
export function Reveal({ children, delay = 0, className }: { children: ReactNode; delay?: number; className?: string }) {
  const ref = useRef<HTMLDivElement>(null);
  const reduced = useReducedMotionPref();
  const panel = usePanel();
  const [armed, setArmed] = useState(false);
  const inView = useInView(ref, { once: true, margin: "0px 0px -10% 0px", root: panel?.scroller });

  useEffect(() => {
    const el = ref.current;
    if (!el || reduced) return;
    const root = panel?.scroller.current;
    const bottom = root ? root.getBoundingClientRect().bottom : window.innerHeight;
    if (el.getBoundingClientRect().top > bottom) setArmed(true);
  }, [reduced, panel]);

  const hidden = armed && !inView;
  return (
    <motion.div
      ref={ref}
      className={className}
      initial={false}
      animate={hidden ? { opacity: 0, y: 28 } : { opacity: 1, y: 0 }}
      transition={{ type: "spring", stiffness: 140, damping: 22, delay: hidden ? 0 : delay }}
    >
      {children}
    </motion.div>
  );
}
