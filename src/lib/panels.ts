export type PanelId = "home" | "how" | "inside";

export type Panel = { id: PanelId; label: string };

/*
 * The home page is these three full-screen panels, in this order, followed by
 * the footer. Technical details, Our promise and Privacy policy are separate
 * pages with their own addresses.
 */
export const PANELS: Panel[] = [
  { id: "home", label: "Home" },
  { id: "how", label: "How it works" },
  { id: "inside", label: "Inside the app" },
];

export function panelIndexForHash(hash: string): number {
  const id = hash.replace(/^#/, "");
  return PANELS.findIndex((p) => p.id === id);
}
