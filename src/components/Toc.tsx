import { useEffect, useState } from "react";
import { motion } from "motion/react";

/* Contents list that follows the reader: a marker slides to the section in view. */
export function Toc({ items }: { items: [string, string][] }) {
  const [active, setActive] = useState<string | null>(null);

  useEffect(() => {
    const els = items.map(([id]) => document.getElementById(id)).filter((e): e is HTMLElement => !!e);
    const io = new IntersectionObserver(
      (entries) => {
        const visible = entries.filter((e) => e.isIntersecting).sort((a, b) => a.boundingClientRect.top - b.boundingClientRect.top);
        if (visible[0]) setActive(visible[0].target.id);
      },
      { rootMargin: "-80px 0px -65% 0px" },
    );
    els.forEach((e) => io.observe(e));
    return () => io.disconnect();
  }, [items]);

  return (
    <nav className="toc" aria-labelledby="toc-title">
      <h2 id="toc-title">Contents</h2>
      <ol>
        {items.map(([id, label]) => (
          <li key={id}>
            <a href={`#${id}`} className={active === id ? "is-active" : undefined}>
              {active === id && (
                <motion.span className="toc-marker" layoutId="toc-marker" transition={{ type: "spring", stiffness: 380, damping: 32 }} aria-hidden="true" />
              )}
              {label}
            </a>
          </li>
        ))}
      </ol>
    </nav>
  );
}
