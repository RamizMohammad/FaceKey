import { useEffect, useState, type MouseEvent } from "react";
import { motion } from "motion/react";
import { usePanel } from "../lib/panelContext";

/*
 * Contents list that follows the reader inside the panel: a marker slides to
 * the section in view, and a click scrolls the panel to that section.
 */
export function Toc({ items }: { items: [string, string][] }) {
  const [active, setActive] = useState<string | null>(null);
  const panel = usePanel();

  useEffect(() => {
    const root = panel?.scroller.current ?? null;
    const els = items.map(([id]) => document.getElementById(id)).filter((e): e is HTMLElement => !!e);
    const io = new IntersectionObserver(
      (entries) => {
        const visible = entries
          .filter((e) => e.isIntersecting)
          .sort((a, b) => a.boundingClientRect.top - b.boundingClientRect.top);
        if (visible[0]) setActive(visible[0].target.id);
      },
      { root, rootMargin: "-10% 0px -65% 0px" },
    );
    els.forEach((e) => io.observe(e));
    return () => io.disconnect();
  }, [items, panel]);

  const jump = (e: MouseEvent<HTMLAnchorElement>, id: string) => {
    const root = panel?.scroller.current;
    const el = document.getElementById(id);
    if (!root || !el) return;
    e.preventDefault();
    const top = el.getBoundingClientRect().top - root.getBoundingClientRect().top + root.scrollTop - 24;
    const smooth = !window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    root.scrollTo({ top, behavior: smooth ? "smooth" : "auto" });
    el.setAttribute("tabindex", "-1");
    el.focus({ preventScroll: true });
  };

  return (
    <nav className="toc" aria-labelledby="toc-title">
      <h2 id="toc-title">Contents</h2>
      <ol>
        {items.map(([id, label]) => (
          <li key={id}>
            <a href={`#${id}`} className={active === id ? "is-active" : undefined} onClick={(e) => jump(e, id)}>
              {active === id && (
                <motion.span
                  className="toc-marker"
                  layoutId="toc-marker"
                  transition={{ type: "spring", stiffness: 380, damping: 32 }}
                  aria-hidden="true"
                />
              )}
              {label}
            </a>
          </li>
        ))}
      </ol>
    </nav>
  );
}
