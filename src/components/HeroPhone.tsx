import { type CSSProperties, type PointerEvent } from "react";
import { motion, useMotionValue, useSpring, useTransform } from "motion/react";
import { flatRing } from "../lib/ring";
import { Screen } from "./Device";
import { useFinePointer, useReducedMotionPref } from "../lib/useReducedMotionPref";

/*
 * The landing visual: one large phone showing the countdown home screen, the
 * 72-tick ring around it filling up tick by tick, and two screens fanned out
 * behind it, smaller and dimmer, for depth. The layers drift a little with the
 * pointer, each by a different amount. Everything stays inside its box.
 */

const RING = flatRing(150, 166, 170, 72, 48);

export function HeroPhone() {
  const reduced = useReducedMotionPref();
  const fine = useFinePointer();
  const active = fine && !reduced;
  const px = useMotionValue(0);
  const py = useMotionValue(0);
  const sx = useSpring(px, { stiffness: 90, damping: 18, mass: 0.8 });
  const sy = useSpring(py, { stiffness: 90, damping: 18, mass: 0.8 });

  const frontX = useTransform(sx, (v) => v * 14);
  const frontY = useTransform(sy, (v) => v * 10);
  const frontRY = useTransform(sx, (v) => v * 6);
  const frontRX = useTransform(sy, (v) => v * -5);
  const backX = useTransform(sx, (v) => v * -10);
  const backY = useTransform(sy, (v) => v * -6);
  const ringX = useTransform(sx, (v) => v * 6);
  const ringY = useTransform(sy, (v) => v * 4);

  const onMove = (e: PointerEvent<HTMLDivElement>) => {
    if (!active) return;
    const r = e.currentTarget.getBoundingClientRect();
    px.set(((e.clientX - r.left) / r.width - 0.5) * 2);
    py.set(((e.clientY - r.top) / r.height - 0.5) * 2);
  };
  const onLeave = () => { px.set(0); py.set(0); };

  return (
    <div className="hero-visual" onPointerMove={onMove} onPointerLeave={onLeave} aria-hidden="true">
      <motion.svg
        className="hero-ring"
        viewBox="0 0 340 340"
        strokeWidth={3.4}
        focusable="false"
        style={active ? { x: ringX, y: ringY } : undefined}
      >
        {RING.map((t, i) => (
          <line
            key={i}
            className={t.on ? "on" : "off"}
            style={{ "--i": i } as CSSProperties}
            x1={t.x1}
            y1={t.y1}
            x2={t.x2}
            y2={t.y2}
          />
        ))}
      </motion.svg>

      <motion.div className="hero-back" style={active ? { x: backX, y: backY } : undefined}>
        <div className="hero-back-phone is-left">
          <div className="device"><Screen name="scan-circle" eager /></div>
        </div>
        <div className="hero-back-phone is-right">
          <div className="device"><Screen name="passkeys" eager /></div>
        </div>
      </motion.div>

      <motion.div
        className="hero-front"
        style={active ? { x: frontX, y: frontY, rotateY: frontRY, rotateX: frontRX, transformPerspective: 1000 } : undefined}
      >
        <div className="device"><Screen name="home" eager /></div>
      </motion.div>
    </div>
  );
}
