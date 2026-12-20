export type HousingPoint = { id: number; cost: number; score: number };

// Minimise monthly cost and maximise suitability. Exact ties are equally good.
export function dominates(a: HousingPoint, b: HousingPoint) {
  return a.cost <= b.cost && a.score >= b.score && (a.cost < b.cost || a.score > b.score);
}

export function paretoFrontier(points: HousingPoint[]) {
  const sorted = [...points].sort((a, b) => a.cost - b.cost || b.score - a.score);
  const frontier: HousingPoint[] = [];
  for (const point of sorted) {
    const best = frontier.at(-1);
    if (!best || !dominates(best, point)) frontier.push(point);
  }
  return frontier;
}
