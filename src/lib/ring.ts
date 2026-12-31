export type Tick = { on: boolean; x1: string; y1: string; x2: string; y2: string };

/** The flat FaceKey mark: 72 radial ticks, the first 48 (two thirds) in cobalt. */
export function flatRing(r1 = 137, r2 = 150, c = 170, count = 72, onCount = 48): Tick[] {
  const ticks: Tick[] = [];
  for (let i = 0; i < count; i++) {
    const a = ((i * 360) / count - 90) * (Math.PI / 180);
    ticks.push({
      on: i < onCount,
      x1: (c + r1 * Math.cos(a)).toFixed(2),
      y1: (c + r1 * Math.sin(a)).toFixed(2),
      x2: (c + r2 * Math.cos(a)).toFixed(2),
      y2: (c + r2 * Math.sin(a)).toFixed(2),
    });
  }
  return ticks;
}
