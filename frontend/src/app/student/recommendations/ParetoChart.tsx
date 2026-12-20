"use client";

import Link from "next/link";
import { useState } from "react";
import { formatRupees } from "@/lib/listingLabels";
import { dominates, type HousingPoint } from "@/lib/paretoUtils";
import type { RecommendedListing } from "@/lib/types";

type Props = {
  points: HousingPoint[];
  frontier: HousingPoint[];
  items: RecommendedListing[];
  only: boolean;
  onFilter: (only: boolean) => void;
};

export default function ParetoChart({ points, frontier, items, only, onFilter }: Props) {
  const [selected, setSelected] = useState<number | null>(null);
  if (!frontier.length) return null;
  const shown = only ? frontier : points;
  const active = shown.find((p) => p.id === selected) ?? frontier[0];
  const better = frontier.find((p) => dominates(p, active));
  const savings = better && (better.cost === active.cost ? "the same monthly cost" : formatRupees(active.cost - better.cost) + " less per month");
  const gain = better && (better.score === active.score ? "the same score" : (better.score - active.score) + " more suitability points");
  const names = new Map(items.map((item) => [item.listingId, item.title]));
  const optimal = new Set(frontier.map((p) => p.id));
  const minCost = Math.min(...points.map((p) => p.cost));
  const maxCost = Math.max(...points.map((p) => p.cost));
  const low = Math.max(0, Math.floor(Math.min(...points.map((p) => p.score)) / 10) * 10 - 10);
  const x = (p: HousingPoint) => maxCost === minCost ? 50 : 100 * (p.cost - minCost) / (maxCost - minCost);
  const y = (p: HousingPoint) => 100 * (100 - p.score) / (100 - low);
  const label = (p: HousingPoint) => names.get(p.id) + " · " + formatRupees(p.cost) + " · " + p.score + "/100";

  return (
    <section className="space-y-4 rounded-lg border border-slate-200 bg-white p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-semibold">Pareto frontier</h2>
        <span className="rounded-full bg-teal-50 px-3 py-1 text-sm font-medium text-teal-800">{frontier.length} of {points.length} on frontier</span>
      </div>
      <p className="text-sm text-slate-600">Look toward the upper left for higher suitability at a lower monthly cost.
        A teal point means no other recommendation improves one measure without worsening the other.</p>
      <div className="rounded-2xl bg-slate-50 p-4">
        <p className="text-xs font-semibold text-slate-600">Suitability ↑</p>
        <div className="relative my-5 mr-5 ml-9 h-52">
          {[0, 25, 50, 75, 100].map((t) => (
            <div key={t} className="absolute w-full border-t border-slate-200" style={{ top: t + "%" }}>
              <span className="absolute right-full -translate-y-1/2 pr-2 text-xs text-slate-500">{100 - (100 - low) * t / 100}</span>
            </div>
          ))}
          <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true" className="absolute inset-0 h-full w-full overflow-visible">
            <polyline points={frontier.map((p) => x(p) + "," + y(p)).join(" ")}
              fill="none" stroke="var(--primary)" strokeWidth="2" vectorEffect="non-scaling-stroke" />
          </svg>
          {shown.map((p) => (
            <button type="button" key={p.id} aria-label={label(p)} title={label(p)} aria-pressed={active.id === p.id}
              onClick={() => setSelected(p.id)} className="absolute grid w-9 -translate-x-1/2 -translate-y-1/2 place-items-center rounded-full"
              style={{ left: x(p) + "%", top: y(p) + "%", zIndex: active.id === p.id ? 3 : optimal.has(p.id) ? 2 : 1 }}>
              <span className={"block rounded-full border-2 border-white " +
                (optimal.has(p.id) ? "size-4 bg-teal-700" : "size-3.5 bg-slate-400") +
                (active.id === p.id ? " ring-2 ring-slate-900 ring-offset-1" : "")} />
            </button>
          ))}
        </div>
        <div className="flex justify-between text-xs text-slate-600">
          <span>{formatRupees(minCost)}</span><span>Monthly cost →</span><span>{formatRupees(maxCost)}</span>
        </div>
      </div>
      <label className="block text-sm font-medium">Inspect a point
        <select value={active.id} onChange={(e) => setSelected(Number(e.target.value))} className="mt-1 block w-full border border-slate-300 bg-white px-3">
          {shown.map((p) => <option key={p.id} value={p.id}>{label(p)}</option>)}
        </select>
      </label>
      <div aria-live="polite" className="text-sm text-slate-700">
        <Link className="font-semibold text-teal-800 underline" href={"/listings/" + active.id}>{names.get(active.id)}</Link>
        {" · "}{formatRupees(active.cost)}/month · {active.score}/100
        <p className="mt-1">{better ? "Consider " + names.get(better.id) + " — " + savings + " and " + gain + "." : "On the frontier for this set of recommendations."}</p>
      </div>
      <label className="flex min-h-11 items-center gap-3 rounded-xl bg-teal-50 px-3 text-sm font-semibold text-teal-900">
        <input type="checkbox" checked={only} onChange={(e) => onFilter(e.target.checked)} />
        Show only Pareto-optimal homes below
      </label>
    </section>
  );
}
