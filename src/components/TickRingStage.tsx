import { useEffect, useRef, useState, type ReactNode, type Ref } from "react";
import { flatRing } from "../lib/ring";
import { useReducedMotionPref } from "../lib/useReducedMotionPref";

/*
 * The 72-tick ring orbiting the phone in the Home hero, after the turning
 * spiral in the reference video. Two copies of the ring are drawn: ticks on
 * the far side go in the copy behind the phone, ticks on the near side in the
 * copy in front of it. The prerendered page shows the flat ring; motion starts
 * after the page loads, and stays off for reduced motion or after Pause.
 */

const C = 170, R1 = 137, R2 = 150, SW = 3.3;
const FOCAL = 620, SPIN_MS = 48000, TILT_MS = 15000, SWAY_MS = 23000;
const TICKS = flatRing();
const N = TICKS.length;
const STEP = 360 / N;
const rad = (d: number) => (d * Math.PI) / 180;

function project(r: number, a: number, cosT: number, sinT: number, cosY: number, sinY: number) {
  const x = r * Math.cos(a), y = r * Math.sin(a);
  const y2 = y * cosT, z2 = y * sinT;
  const x3 = x * cosY + z2 * sinY;
  const z3 = -x * sinY + z2 * cosY;
  const s = FOCAL / (FOCAL - z3);
  return { x: C + x3 * s, y: C + y2 * s, z: z3, s };
}

function setLine(l: SVGLineElement, p1: { x: number; y: number }, p2: { x: number; y: number }, w: string, o: string) {
  l.setAttribute("x1", p1.x.toFixed(2));
  l.setAttribute("y1", p1.y.toFixed(2));
  l.setAttribute("x2", p2.x.toFixed(2));
  l.setAttribute("y2", p2.y.toFixed(2));
  l.style.strokeWidth = w;
  l.style.opacity = o;
}

function Ring({ className, svgRef }: { className: string; svgRef: Ref<SVGSVGElement> }) {
  return (
    <svg ref={svgRef} className={className} viewBox="0 0 340 340" strokeWidth={SW} aria-hidden="true" focusable="false">
      {TICKS.map((t, i) => (
        <line key={i} className={t.on ? "on" : "off"} x1={t.x1} y1={t.y1} x2={t.x2} y2={t.y2} />
      ))}
    </svg>
  );
}

export function TickRingStage({ children }: { children: ReactNode }) {
  const stageRef = useRef<HTMLDivElement>(null);
  const backRef = useRef<SVGSVGElement>(null);
  const frontRef = useRef<SVGSVGElement>(null);
  const reduced = useReducedMotionPref();
  const [mounted, setMounted] = useState(false);
  const [paused, setPaused] = useState(false);
  const elapsed = useRef(0);

  useEffect(() => setMounted(true), []);

  useEffect(() => {
    const stage = stageRef.current, back = backRef.current, front = frontRef.current;
    if (!mounted || !stage || !back || !front) return;
    const backLines = Array.from(back.querySelectorAll("line"));
    const frontLines = Array.from(front.querySelectorAll("line"));

    const restoreFlat = () => {
      backLines.forEach((l, i) => {
        const t = TICKS[i];
        l.setAttribute("x1", t.x1); l.setAttribute("y1", t.y1);
        l.setAttribute("x2", t.x2); l.setAttribute("y2", t.y2);
        l.style.strokeWidth = ""; l.style.opacity = "";
      });
      stage.classList.remove("is-moving");
    };

    if (reduced) { restoreFlat(); return; }

    const draw = (t: number) => {
      const spin = (t / SPIN_MS) * 360;
      const tilt = rad(62 + 8 * Math.sin((t / TILT_MS) * 2 * Math.PI));
      const sway = rad(10 * Math.sin((t / SWAY_MS) * 2 * Math.PI));
      const cosT = Math.cos(tilt), sinT = Math.sin(tilt);
      const cosY = Math.cos(sway), sinY = Math.sin(sway);
      for (let i = 0; i < N; i++) {
        const a = rad(i * STEP - 90 + spin);
        const p1 = project(R1, a, cosT, sinT, cosY, sinY);
        const p2 = project(R2, a, cosT, sinT, cosY, sinY);
        const depth = (p1.z + p2.z) / 2 / R2;
        const near = (depth + 1) / 2;
        const w = ((SW * 1.3 * (p1.s + p2.s)) / 2).toFixed(2);
        const o = (0.25 + 0.75 * near).toFixed(3);
        const isFront = depth > 0;
        setLine(backLines[i], p1, p2, w, isFront ? "0" : o);
        setLine(frontLines[i], p1, p2, w, isFront ? o : "0");
      }
    };

    stage.classList.add("is-moving");
    let raf = 0, start = 0, onScreen = true;

    const frame = (now: number) => {
      if (!start) start = now - elapsed.current;
      elapsed.current = now - start;
      draw(elapsed.current);
      raf = requestAnimationFrame(frame);
    };
    const stop = () => { if (raf) cancelAnimationFrame(raf); raf = 0; start = 0; };
    const run = () => {
      if (paused || !onScreen) { stop(); draw(elapsed.current); return; }
      if (!raf) raf = requestAnimationFrame(frame);
    };

    const io = new IntersectionObserver((entries) => { onScreen = entries[0].isIntersecting; run(); });
    io.observe(stage);
    run();
    return () => { io.disconnect(); stop(); };
  }, [mounted, reduced, paused]);

  return (
    <div className="stage" ref={stageRef}>
      <Ring className="ring ring-back" svgRef={backRef} />
      {children}
      <Ring className="ring ring-front" svgRef={frontRef} />
      {mounted && !reduced && (
        <button className="motion-toggle" type="button" onClick={() => setPaused((p) => !p)}>
          {paused ? "Play motion" : "Pause motion"}
        </button>
      )}
    </div>
  );
}
