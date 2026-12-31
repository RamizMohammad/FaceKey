import { useRef, useState } from "react";
import { motion, useMotionValueEvent, useScroll, useTransform } from "motion/react";
import { flatRing } from "../lib/ring";
import { usePanel } from "../lib/panelContext";

/*
 * How it works, as a pinned scroll story inside its panel. The section is tall
 * and its content stays in the frame while the panel scrolls: a large phone on the left changes screen,
 * the three steps on the right highlight one by one, a rail of markers on the
 * far left shows where you are, the tick ring behind the phone fills up, and
 * soft blurred words drift behind everything. Without script, step one shows
 * and all three steps are readable.
 */

const STEPS = [
  { label: "Choose FaceKey", text: "Choose FaceKey as a passkey provider in Android settings.", screen: "onboarding", alt: "FaceKey’s first screen, with three setup steps." },
  { label: "Scan your face", text: "Scan your face: look straight, then move your head once around in a circle.", screen: "scan-circle", alt: "Face scan: move your head in a slow circle while the ring lights up." },
  { label: "Use your fingerprint or PIN", text: "Use your fingerprint or PIN once. For the next 45 minutes, your face can unlock your passkeys.", screen: "scan-saved", alt: "Face scan saved. After each fingerprint or PIN, your face unlocks passkeys for 45 minutes." },
];

const TICKS = flatRing(137, 150, 170, 72, 72);

export function StepStory() {
  const ref = useRef<HTMLElement>(null);
  const [active, setActive] = useState(0);
  const [lit, setLit] = useState(24);
  const panel = usePanel();
  const { scrollYProgress } = useScroll({
    container: panel?.scroller,
    target: ref,
    offset: ["start start", "end end"],
  });

  useMotionValueEvent(scrollYProgress, "change", (v) => {
    const p = Math.min(Math.max(v, 0), 1);
    setActive(Math.min(STEPS.length - 1, Math.floor(p * STEPS.length)));
    setLit(24 + Math.round(p * 48));
  });

  const phoneRotate = useTransform(scrollYProgress, [0, 1], [-7, 3]);
  const phoneY = useTransform(scrollYProgress, [0, 1], ["4%", "-4%"]);
  const textX = useTransform(scrollYProgress, [0, 1], ["8%", "-30%"]);
  const textX2 = useTransform(scrollYProgress, [0, 1], ["-24%", "6%"]);

  return (
    <section className="story" id="how-it-works" ref={ref} aria-labelledby="how-title">
      <div className="story-sticky">
        <div className="story-bgtext" aria-hidden="true">
          <motion.span style={{ x: textX }}>On your phone</motion.span>
          <motion.span style={{ x: textX2 }}>Face scan</motion.span>
        </div>

        <ol className="story-rail" aria-hidden="true">
          {STEPS.map((s, i) => (
            <li key={s.screen} className={i === active ? "is-active" : i < active ? "is-done" : undefined}>
              <span>{i + 1}</span>
            </li>
          ))}
        </ol>

        <div className="wrap story-grid">
          <div className="story-visual">
            <svg className="story-ring" viewBox="0 0 340 340" strokeWidth={3.3} aria-hidden="true" focusable="false">
              {TICKS.map((t, i) => (
                <line key={i} className={i < lit ? "on" : "off"} x1={t.x1} y1={t.y1} x2={t.x2} y2={t.y2} />
              ))}
            </svg>
            <motion.div className="story-phone" style={{ rotate: phoneRotate, y: phoneY }}>
              <div className="device">
                <div className="story-screens">
                {STEPS.map((s, i) => (
                  <motion.img
                    key={s.screen}
                    src={`/screens/${s.screen}.webp`}
                    width={600}
                    height={1309}
                    alt={i === active ? s.alt : ""}
                    aria-hidden={i === active ? undefined : true}
                    loading="lazy"
                    decoding="async"
                    className={i === 0 ? "story-screen is-base" : "story-screen"}
                    animate={{ opacity: i === active ? 1 : 0, scale: i === active ? 1 : 1.04 }}
                    transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
                  />
                ))}
                </div>
              </div>
            </motion.div>
          </div>

          <div className="story-text">
            <p className="eyebrow">How it works</p>
            <h2 id="how-title">Three steps</h2>
            <p className="story-count" aria-hidden="true">
              {String(active + 1).padStart(2, "0")} / {String(STEPS.length).padStart(2, "0")}
            </p>
            <ol className="story-steps">
              {STEPS.map((s, i) => (
                <motion.li
                  key={s.screen}
                  className={i === active ? "is-active" : undefined}
                  animate={{ scale: i === active ? 1 : 0.97 }}
                  transition={{ type: "spring", stiffness: 260, damping: 26 }}
                >
                  <span className="story-step-num" aria-hidden="true">{i + 1}</span>
                  <div>
                    <strong>{s.label}</strong>
                    <p>{s.text}</p>
                  </div>
                </motion.li>
              ))}
            </ol>
          </div>
        </div>
      </div>
    </section>
  );
}
