import { createContext, useContext, type RefObject } from "react";

export type PanelState = {
  /** The panel's own scroll area. Scroll effects inside a panel follow this, not the window. */
  scroller: RefObject<HTMLDivElement | null>;
  active: boolean;
};

export const PanelContext = createContext<PanelState | null>(null);

export function usePanel(): PanelState | null {
  return useContext(PanelContext);
}
