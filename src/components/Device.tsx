import { useRef, type PointerEvent, type ReactNode } from "react";
import { motion, useMotionValue, useSpring, useTransform } from "motion/react";
import { useFinePointer, useReducedMotionPref } from "../lib/useReducedMotionPref";

export const ALT: Record<string, string> = {
  onboarding: "FaceKey’s first screen, titled Sign in with your face when your fingers can’t, with three setup steps and a Set up face scan button.",
  consent: "Set up face scan screen, shown before the camera starts: processed only on this phone, saved as an encrypted template, deleted any time in settings, with Agree and continue and Not now.",
  "scan-look": "Face scan, first step: Look straight at the camera, with the face inside a ring of ticks.",
  "scan-circle": "Face scan, second step: Move your head in a slow circle. The ring lights up as the head turns, 62 percent done.",
  "scan-saved": "Face scan saved: a green ring with a tick. After each fingerprint or PIN, your face unlocks passkeys for 45 minutes.",
  "signin-circle": "Signing in to github.com: the site is named at the top, the head moves in a slow circle, and Use PIN is always there.",
  "signin-done": "A green ring means it matched: You’re signed in, taking you back to github.com.",
  miss: "A missed match on github.com: the ring turns red and the screen says how many tries are left.",
  paused: "After the third miss: Face unlock is paused. Use your fingerprint or PIN to turn it back on.",
  "light-dark": "The scan paused because it is too dark. The screen says Turn on a light.",
  home: "FaceKey home screen: a ring counts down 32 minutes of face unlock left, with a Lock now button and recent passkeys below.",
  passkeys: "Passkeys list with a search box and sites such as github.com, google.com and webauthn.io.",
  "passkey-detail": "A passkey’s page for github.com: when it was created, when it was last used, stored only on this phone, and a Delete passkey button.",
  "settings-light": "Settings: face unlock options including Delete face data, the theme choice, and app options.",
};

export type ScreenProps = { name: string; darkVariant?: string; eager?: boolean };

export function Screen({ name, darkVariant, eager }: ScreenProps) {
  const img = (
    <img
      src={`/screens/${name}.webp`}
      width={600}
      height={1309}
      alt={ALT[name] ?? ""}
      loading={eager ? "eager" : "lazy"}
      decoding="async"
    />
  );
  if (!darkVariant) return img;
  return (
    <picture>
      <source srcSet={`/screens/${darkVariant}.webp`} media="(prefers-color-scheme: dark)" />
      {img}
    </picture>
  );
}

/** A phone frame that tilts toward the pointer, like an object you can turn in your hand. */
export function Device({ tilt = true, ...screen }: ScreenProps & { tilt?: boolean }) {
  const ref = useRef<HTMLDivElement>(null);
  const reduced = useReducedMotionPref();
  const fine = useFinePointer();
  const px = useMotionValue(0);
  const py = useMotionValue(0);
  const sx = useSpring(px, { stiffness: 220, damping: 18, mass: 0.6 });
  const sy = useSpring(py, { stiffness: 220, damping: 18, mass: 0.6 });
  const rotateY = useTransform(sx, [-0.5, 0.5], [-9, 9]);
  const rotateX = useTransform(sy, [-0.5, 0.5], [7, -7]);
  const active = tilt && fine && !reduced;

  const onMove = (e: PointerEvent<HTMLDivElement>) => {
    if (!active || !ref.current) return;
    const r = ref.current.getBoundingClientRect();
    px.set((e.clientX - r.left) / r.width - 0.5);
    py.set((e.clientY - r.top) / r.height - 0.5);
  };
  const onLeave = () => { px.set(0); py.set(0); };

  return (
    <div className="device-tilt" onPointerMove={onMove} onPointerLeave={onLeave}>
      <motion.div
        ref={ref}
        className="device"
        style={active ? { rotateX, rotateY, transformPerspective: 900 } : undefined}
      >
        <Screen {...screen} />
      </motion.div>
    </div>
  );
}

export function Shot({
  title,
  text,
  className = "shot",
  ...device
}: ScreenProps & { title?: string; text?: ReactNode; className?: string; tilt?: boolean }) {
  return (
    <figure className={className}>
      <Device {...device} />
      {title && (
        <figcaption>
          <strong>{title}</strong>
          {text}
        </figcaption>
      )}
    </figure>
  );
}
