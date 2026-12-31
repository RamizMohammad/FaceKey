import { useRef, type CSSProperties } from "react";
import { motion, useScroll, useTransform } from "motion/react";

/*
 * Intro: the app screens stand in a long row on dark navy, receding into the
 * distance to the right. As the page scrolls, the row swings round toward the
 * viewer and slides away. Decorative only: the same screens appear with
 * descriptions further down the page.
 */
const ROW = [
  "home", "scan-circle", "signin-circle", "signin-done", "passkeys",
  "consent", "scan-saved", "passkey-detail", "settings-light", "miss", "paused", "onboarding",
];

export function IntroRow() {
  const ref = useRef<HTMLDivElement>(null);
  const { scrollYProgress } = useScroll({ target: ref, offset: ["start end", "end start"] });
  const rotateY = useTransform(scrollYProgress, [0.35, 1], [-34, -12]);
  const x = useTransform(scrollYProgress, [0.35, 1], ["0%", "-16%"]);
  const y = useTransform(scrollYProgress, [0.35, 1], ["0%", "-8%"]);

  return (
    <div className="intro-row-wrap" ref={ref} aria-hidden="true">
      <motion.div className="intro-row" style={{ rotateY, x, y }}>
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
