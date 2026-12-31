import { type CSSProperties } from "react";
import { motion } from "motion/react";
import { usePanel } from "../lib/panelContext";

/*
 * Intro: the app screens stand in a long row on dark navy, receding into the
 * distance to the right. Each time the intro panel comes into view the row
 * swings in from a steeper angle and settles. Decorative only: the same
 * screens appear with descriptions in the other panels.
 */
const ROW = [
  "home", "scan-circle", "signin-circle", "signin-done", "passkeys",
  "consent", "scan-saved", "passkey-detail", "settings-light", "miss", "paused", "onboarding",
];

export function IntroRow() {
  const panel = usePanel();
  const active = panel ? panel.active : true;

  return (
    <div className="intro-row-wrap" aria-hidden="true">
      <motion.div
        className="intro-row"
        initial={false}
        animate={active ? { rotateY: -34, x: "0%", opacity: 1 } : { rotateY: -58, x: "12%", opacity: 0.4 }}
        transition={{ type: "spring", stiffness: 60, damping: 18, mass: 1.1 }}
      >
        {ROW.map((name, i) => (
          <div className="intro-phone" key={name} style={{ "--i": i } as CSSProperties}>
            <div className="device">
              <img src={`/screens/${name}.webp`} width={600} height={1309} alt="" loading={i < 5 ? "eager" : "lazy"} decoding="async" />
            </div>
          </div>
        ))}
      </motion.div>
    </div>
  );
}
