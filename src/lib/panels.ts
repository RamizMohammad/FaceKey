import type { RouteKey } from "./routes";

export type PanelId = "home" | "how" | "inside" | "technical" | "promise" | "privacy";

export type Panel = {
  id: PanelId;
  label: string;
  /** Which page in the top navigation this panel belongs to. */
  page: RouteKey;
};

/* The whole site is one page made of these panels, in this order. */
export const PANELS: Panel[] = [
  { id: "home", label: "Home", page: "home" },
  { id: "how", label: "How it works", page: "home" },
  { id: "inside", label: "Inside the app", page: "home" },
  { id: "technical", label: "Technical details", page: "technical" },
  { id: "promise", label: "Our promise", page: "promise" },
  { id: "privacy", label: "Privacy policy", page: "privacy" },
];

export function panelIndexForRoute(key: RouteKey): number {
  const i = PANELS.findIndex((p) => p.id === key);
  return i < 0 ? 0 : i;
}

export function panelIndexForHash(hash: string): number {
  const id = hash.replace(/^#/, "");
  return PANELS.findIndex((p) => p.id === id);
}
