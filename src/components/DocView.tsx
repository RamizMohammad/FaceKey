import { useMemo, useRef, type ReactNode } from "react";
import { PanelContext } from "../lib/panelContext";

/*
 * A separate page (Technical details, Our promise, Privacy policy): an ordinary
 * readable page that scrolls inside the frame, with the footer at its end.
 * Contents lists and reveal effects follow this scroll area.
 */
export function DocView({ children }: { children: ReactNode }) {
  const scroller = useRef<HTMLDivElement>(null);
  const ctx = useMemo(() => ({ scroller, active: true }), []);
  return (
    <div className="doc-scroll" ref={scroller}>
      <PanelContext.Provider value={ctx}>{children}</PanelContext.Provider>
    </div>
  );
}
