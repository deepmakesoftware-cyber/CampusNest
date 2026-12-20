"use client";

import { useState } from "react";
import { formatRupees } from "@/lib/listingLabels";

// Cost-versus-commute scatter: one dot per compared listing (max 6), x = estimated one-way minutes,
// y = estimated monthly total. Best-value listings (the Pareto frontier) are drawn larger and joined by a
// dashed line; the others are lighter. Direct name labels, no legend box. The table below is the text alternative.

export type ChartPoint = { id: number; label: string; minutes: number; monthly: number; modeLabel: string };

const W = 640;
const H = 300;
const PAD = { top: 20, right: 24, bottom: 44, left: 72 };
const INK_MUTED = "#78716c"; // stone-500
const GRID = "#e7e5e4"; // stone-200
const MARK = "#285737"; // brand-700 (forest green)
const DOMINATED = "#a8a29e"; // stone-400
const SURFACE = "#ffffff";

function niceMax(value: number, step: number) {
  return Math.max(step, Math.ceil(value / step) * step);
}

export default function CostCommuteChart({ points, bestValue = [] }: { points: ChartPoint[]; bestValue?: number[] }) {
  const [hover, setHover] = useState<number | null>(null);
  if (points.length === 0) return null;

  const xMax = niceMax(Math.max(...points.map((p) => p.minutes)) * 1.15, 10);
  const yMax = niceMax(Math.max(...points.map((p) => p.monthly)) * 1.15, 2000);
  const x = (m: number) => PAD.left + (m / xMax) * (W - PAD.left - PAD.right);
  const y = (r: number) => H - PAD.bottom - (r / yMax) * (H - PAD.top - PAD.bottom);
  const xTicks = Array.from({ length: 5 }, (_, i) => Math.round((xMax / 4) * i));
  const yTicks = Array.from({ length: 5 }, (_, i) => Math.round((yMax / 4) * i));
  const active = points.find((p) => p.id === hover) ?? null;
  const frontier = points.filter((p) => bestValue.includes(p.id)).sort((a, b) => a.minutes - b.minutes);

  return (
    <figure className="relative">
      <svg viewBox={`0 0 ${W} ${H}`} className="h-auto w-full" role="img" aria-label="Estimated monthly cost against estimated commute time for each compared listing">
        {/* recessive grid and axes */}
        {yTicks.map((t) => (
          <g key={`y${t}`}>
            <line x1={PAD.left} x2={W - PAD.right} y1={y(t)} y2={y(t)} stroke={GRID} strokeWidth={1} />
            <text x={PAD.left - 8} y={y(t)} textAnchor="end" dominantBaseline="middle" fontSize={11} fill={INK_MUTED}>
              {formatRupees(t)}
            </text>
          </g>
        ))}
        {xTicks.map((t) => (
          <text key={`x${t}`} x={x(t)} y={H - PAD.bottom + 18} textAnchor="middle" fontSize={11} fill={INK_MUTED}>
            {t} min
          </text>
        ))}
        <text x={(PAD.left + W - PAD.right) / 2} y={H - 6} textAnchor="middle" fontSize={11} fill={INK_MUTED}>
          Estimated one-way commute
        </text>

        {frontier.length > 1 && (
          <polyline
            points={frontier.map((p) => `${x(p.minutes)},${y(p.monthly)}`).join(" ")}
            fill="none"
            stroke={MARK}
            strokeWidth={2}
            strokeDasharray="6 4"
            opacity={0.6}
          />
        )}
        {points.map((p) => (
          <g key={p.id}>
            {/* larger invisible hit target than the mark */}
            <circle cx={x(p.minutes)} cy={y(p.monthly)} r={16} fill="transparent" onMouseEnter={() => setHover(p.id)} onMouseLeave={() => setHover(null)} onFocus={() => setHover(p.id)} onBlur={() => setHover(null)} tabIndex={0} aria-label={`${p.label}: ${p.minutes} minutes, ${formatRupees(p.monthly)} per month`} />
            <circle cx={x(p.minutes)} cy={y(p.monthly)} r={(hover === p.id ? 2 : 0) + (bestValue.includes(p.id) ? 7 : 5)} fill={bestValue.includes(p.id) ? MARK : DOMINATED} stroke={SURFACE} strokeWidth={2} pointerEvents="none" />
            <text
              x={x(p.minutes) > W * 0.6 ? x(p.minutes) - 10 : x(p.minutes) + 10}
              y={y(p.monthly) - 8}
              textAnchor={x(p.minutes) > W * 0.6 ? "end" : "start"}
              fontSize={12}
              fill="#1c1917"
              pointerEvents="none"
            >
              {p.label}
            </text>
          </g>
        ))}
      </svg>
      {active && (
        <div
          className="pointer-events-none absolute rounded-md border border-stone-200 bg-surface px-3 py-2 text-xs shadow-md"
          style={{ left: `${(x(active.minutes) / W) * 100}%`, top: `${(y(active.monthly) / H) * 100}%`, transform: "translate(12px, 12px)" }}
        >
          <div className="font-medium text-stone-900">{active.label}</div>
          <div className="text-stone-600">≈ {active.minutes} min by {active.modeLabel}</div>
          <div className="text-stone-600">≈ {formatRupees(active.monthly)} per month (estimated)</div>
          {bestValue.includes(active.id) && <div className="font-medium text-brand-800">Best value</div>}
        </div>
      )}
      <figcaption className="mt-1 text-xs text-stone-500">
        Lower-left is cheaper and closer. Dark dots joined by the dashed line are <b>best value</b>: no other listing is both
        cheaper and quicker to reach. Both axes are estimates; listings without a known total are not plotted.
      </figcaption>
    </figure>
  );
}
