"use client";

import TrainRoute from "@/components/TrainRoute";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useMemo, useState, type ReactNode } from "react";
import CostCommuteChart, { type ChartPoint } from "@/components/CostCommuteChart";
import { toast } from "@/components/Toast";
import { FreshnessNote, OwnerCheckedBadge, SampleBadge } from "@/components/TrustBadges";
import { FormMessage } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";
import { MAX_COMPARE, useCompareSelection } from "@/lib/compare";
import { CHARGE_TYPE_LABELS, GENDER_POLICY_LABELS, ROOM_TYPE_LABELS, formatDate, formatRupees } from "@/lib/listingLabels";
import type {
  CommuteOption, ComparedListing, Comparison, FareRuleView, ListingReviews, Preferences, PublicListingDetail,
  RecommendedListing, SuitabilityResult, TravelMode,
} from "@/lib/types";

const MODE_LABELS: Record<Exclude<TravelMode, "ANY">, string> = {
  WALK: "Walking",
  AUTO_RICKSHAW: "Auto-rickshaw",
  BUS: "BEST bus",
  LOCAL_TRAIN: "Local train",
};
const MODES = Object.keys(MODE_LABELS) as Exclude<TravelMode, "ANY">[];

type Choice = "SUGGESTED" | Exclude<TravelMode, "ANY">;

/** Extra facts for each compared listing, loaded from the listing, score and review endpoints. */
type Extra = {
  score: SuitabilityResult | null;
  needsPreferences: boolean;
  detail: PublicListingDetail | null;
  reviews: ListingReviews | null;
};

function chosenOption(item: ComparedListing, choice: Choice): CommuteOption | null {
  const mode = choice === "SUGGESTED" ? item.suggestedMode : choice;
  return item.commuteOptions.find((o) => o.mode === mode && o.available) ?? null;
}

/** Overall monthly cost for the chosen mode: only when every part is known (never a guess). */
function total(item: ComparedListing, option: CommuteOption | null): number | null {
  if (!option || option.monthlyCost === null) return null;
  return item.monthlyRent + item.compulsoryMonthlyCharges + option.monthlyCost;
}

/** "₹500 under" / "₹1,000 over" / "exactly on" a budget. */
function vsBudget(amount: number, budget: number): ReactNode {
  if (amount === budget) return <span className="text-stone-700">Exactly on budget</span>;
  return amount < budget
    ? <span className="text-emerald-800">{formatRupees(budget - amount)} under</span>
    : <span className="font-medium text-amber-800">{formatRupees(amount - budget)} over</span>;
}

/** Indexes of the best value in a row, or none when fewer than two are known or they are all equal. */
function best(values: (number | null)[], prefer: "min" | "max"): Set<number> {
  const known = values.filter((v): v is number => v !== null);
  if (known.length < 2) return new Set();
  const target = prefer === "min" ? Math.min(...known) : Math.max(...known);
  if (known.every((v) => v === target)) return new Set();
  return new Set(values.flatMap((v, i) => (v === target ? [i] : [])));
}

async function loadExtra(id: number): Promise<Extra> {
  const [score, detail, reviews] = await Promise.allSettled([
    api<RecommendedListing>(`/api/v1/student/recommendations/listings/${id}`),
    api<PublicListingDetail>(`/api/v1/listings/${id}`),
    api<ListingReviews>(`/api/v1/listings/${id}/reviews`),
  ]);
  return {
    score: score.status === "fulfilled" ? score.value.result : null,
    needsPreferences: score.status === "rejected" && score.reason instanceof ApiError && score.reason.status === 409,
    detail: detail.status === "fulfilled" ? detail.value : null,
    reviews: reviews.status === "fulfilled" ? reviews.value : null,
  };
}

export default function CompareView() {
  const params = useSearchParams();
  const router = useRouter();
  const ids = params.get("ids") ?? "";
  const { clear, remove } = useCompareSelection();
  const [days, setDays] = useState("22");
  const [appliedDays, setAppliedDays] = useState(22);
  const [choice, setChoice] = useState<Choice>("SUGGESTED");
  const [data, setData] = useState<Comparison | null>(null);
  const [extras, setExtras] = useState<Record<number, Extra>>({});
  const [fares, setFares] = useState<FareRuleView[]>([]);
  const [prefs, setPrefs] = useState<Preferences | null>(null);
  const [error, setError] = useState<{ text: string; code?: string } | null>(null);

  useEffect(() => {
    if (!ids) return;
    api<Comparison>(`/api/v1/student/compare?ids=${encodeURIComponent(ids)}&daysPerMonth=${appliedDays}`)
      .then((d) => {
        setData(d);
        setError(null);
      })
      .catch((e) => setError({ text: errorMessage(e), code: e instanceof ApiError ? e.code : undefined }));
  }, [ids, appliedDays]);

  useEffect(() => {
    if (!ids) return;
    const list = ids.split(",").map(Number).filter((n) => Number.isInteger(n) && n > 0);
    let cancelled = false;
    Promise.all(list.map(async (id) => [id, await loadExtra(id)] as const)).then((pairs) => {
      if (!cancelled) setExtras(Object.fromEntries(pairs));
    });
    return () => {
      cancelled = true;
    };
  }, [ids]);

  useEffect(() => {
    api<FareRuleView[]>("/api/v1/fare-rules").then(setFares).catch(() => setFares([]));
    api<Preferences>("/api/v1/student/preferences").then(setPrefs).catch(() => setPrefs(null));
  }, []);

  const points: ChartPoint[] = useMemo(() => {
    if (!data) return [];
    return data.items.flatMap((item) => {
      const option = chosenOption(item, choice);
      const t = total(item, option);
      return option && t !== null
        ? [{ id: item.listingId, label: item.title, minutes: option.minutes, monthly: t, modeLabel: MODE_LABELS[option.mode as keyof typeof MODE_LABELS].toLowerCase() }]
        : [];
    });
  }, [data, choice]);

  function removeFromComparison(id: number) {
    remove(id);
    toast("Removed from compare", "info");
    const remaining = ids.split(",").filter((x) => x !== String(id));
    router.replace(remaining.length >= 2 ? `/student/compare?ids=${remaining.join(",")}` : "/student/compare");
  }

  if (!ids) {
    return (
      <div className="rounded-lg border border-dashed border-stone-300 bg-surface p-8 text-center text-stone-600">
        Choose 2 to {MAX_COMPARE} listings with “+ Compare” on the search or recommendations page.{" "}
        <Link href="/listings" className="text-brand-700 underline underline-offset-4">Browse listings</Link>
      </div>
    );
  }
  if (error) {
    return (
      <div className="space-y-3">
        <FormMessage kind="error">{error.text}</FormMessage>
        {error.code === "COLLEGE_REQUIRED" && <Link href="/account" className="text-brand-700 underline underline-offset-4">Add your college</Link>}
      </div>
    );
  }
  if (!data) return <p className="text-stone-600">Comparing…</p>;

  const sources = Array.from(new Map(fares.map((f) => [f.sourceName, f])).values());
  const items = data.items;
  const extra = (i: ComparedListing): Extra | undefined => extras[i.listingId];
  const totals = items.map((i) => total(i, chosenOption(i, choice)));
  const coreAmenities = (items.map((i) => extra(i)?.detail).find(Boolean)?.amenities ?? []).filter((a) => a.core);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-stone-900">Compare listings</h1>
          <p className="mt-1 text-stone-600">
            {items.length} listings side by side. Rent and charges come from the listings. Travel times and transport costs are <strong>estimates</strong> for trips to {data.collegeShortName}, not confirmed amounts. The best value in each row is marked.
          </p>
        </div>
        <button type="button" onClick={clear} className="text-sm text-stone-600 underline underline-offset-4">Clear shortlist</button>
      </div>

      <div className="flex flex-wrap items-end gap-4 rounded-lg border border-stone-200 bg-surface p-4 text-sm">
        <div>
          <label htmlFor="mode" className="block font-medium text-stone-800">Assume travel by</label>
          <select id="mode" value={choice} onChange={(e) => setChoice(e.target.value as Choice)} className="mt-1 rounded-md border border-stone-300 bg-surface px-2 py-1.5">
            <option value="SUGGESTED">Suggested (cheapest within your {data.maxCommuteMinutes}-min limit)</option>
            {MODES.map((m) => <option key={m} value={m}>{MODE_LABELS[m]}</option>)}
          </select>
        </div>
        <form onSubmit={(e) => { e.preventDefault(); const n = Number(days); if (n >= 1 && n <= 31) setAppliedDays(n); }}>
          <label htmlFor="days" className="block font-medium text-stone-800">College days per month</label>
          <div className="mt-1 flex gap-2">
            <input id="days" value={days} onChange={(e) => setDays(e.target.value)} inputMode="numeric" className="w-20 rounded-md border border-stone-300 px-2 py-1.5" />
            <button type="submit" className="rounded-md border border-stone-300 px-3 hover:border-brand-600">Update</button>
          </div>
        </form>
        <p className="text-stone-500">Each day counts as 2 trips (there and back).</p>
      </div>

      {points.length >= 1 && (
        <section className="rounded-lg border border-stone-200 bg-surface p-4">
          <h2 className="font-semibold text-stone-900">Estimated monthly cost vs commute time</h2>
          <CostCommuteChart points={points} bestValue={data.bestValueByMode[choice] ?? []} />
        </section>
      )}

      <section className="overflow-x-auto rounded-lg border border-stone-200 bg-surface">
        <table className="min-w-full text-left text-sm">
          <caption className="sr-only">Comparison of selected listings</caption>
          <thead className="border-b border-stone-200 bg-stone-50 align-top">
            <tr>
              <th scope="col" className="w-36 px-4 py-3 font-medium text-stone-600"> </th>
              {items.map((item) => (
                <th key={item.listingId} scope="col" className="min-w-40 px-4 py-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <Link href={`/listings/${item.listingId}`} className="font-semibold text-stone-900 hover:text-brand-700 hover:underline">{item.title}</Link>
                      <div className="font-normal text-stone-600">{item.locality}</div>
                    </div>
                    <button
                      type="button"
                      onClick={() => removeFromComparison(item.listingId)}
                      className="flex h-7 w-7 flex-none items-center justify-center rounded-full text-stone-400 hover:bg-red-50 hover:text-red-700"
                      aria-label={`Remove ${item.title} from the comparison`}
                      title="Remove from comparison"
                    >
                      ×
                    </button>
                  </div>
                  <div className="mt-1 flex flex-wrap gap-1">
                    {item.sampleData && <SampleBadge />}
                    {(data.bestValueByMode[choice] ?? []).includes(item.listingId) && <BestValueBadge />}
                  </div>
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-stone-100">
            <Section label="Fit for you" span={items.length + 1} />
            <Row
              label="Your suitability score"
              best={best(items.map((i) => extra(i)?.score?.totalScore ?? null), "max")}
              bestLabel="Best match"
            >
              {items.map((i) => <ScoreCell key={i.listingId} extra={extra(i)} />)}
            </Row>

            <Section label="Cost" span={items.length + 1} />
            <Row label="Room compared">{items.map((i) => ROOM_TYPE_LABELS[i.roomType])}</Row>
            <Row label="Rent / month" best={best(items.map((i) => i.monthlyRent), "min")} bestLabel="Lowest">
              {items.map((i) => formatRupees(i.monthlyRent))}
            </Row>
            {prefs?.rentBudget != null && (
              <Row label={`Rent vs your ${formatRupees(prefs.rentBudget)} rent budget`}>
                {items.map((i) => <span key={i.listingId}>{vsBudget(i.monthlyRent, prefs.rentBudget!)}</span>)}
              </Row>
            )}
            <Row label="Bills every tenant pays / month">
              {items.map((i) => (i.compulsoryMonthlyCharges ? formatRupees(i.compulsoryMonthlyCharges) : "None listed"))}
            </Row>
            {prefs?.billsBudget != null && (
              <Row label={`Bills vs your ${formatRupees(prefs.billsBudget)} bills budget`}>
                {items.map((i) => <span key={i.listingId}>{vsBudget(i.compulsoryMonthlyCharges, prefs.billsBudget!)}</span>)}
              </Row>
            )}
            <Row label="Monthly bills, item by item">
              {items.map((i) => {
                const d = extra(i)?.detail;
                if (!d) return <Loading key={i.listingId} />;
                const monthly = d.charges.filter((c) => c.frequency === "MONTHLY");
                if (monthly.length === 0) return <span key={i.listingId} className="text-stone-500">None listed</span>;
                return (
                  <ul key={i.listingId} className="space-y-0.5 text-sm">
                    {monthly.map((c, n) => (
                      <li key={n}>
                        {CHARGE_TYPE_LABELS[c.chargeType]} {formatRupees(c.amount)}
                        <span className="text-xs text-stone-500"> · {c.mandatory ? "every tenant" : "optional"}</span>
                      </li>
                    ))}
                  </ul>
                );
              })}
            </Row>
            <Row label="Optional monthly extras">{items.map((i) => (i.optionalMonthlyCharges ? formatRupees(i.optionalMonthlyCharges) : "—"))}</Row>
            <Row label="One-time charges">{items.map((i) => (i.oneTimeCharges ? formatRupees(i.oneTimeCharges) : "—"))}</Row>
            <Row label="Security deposit" best={best(items.map((i) => i.securityDeposit), "min")} bestLabel="Lowest">
              {items.map((i) => (i.securityDeposit !== null ? formatRupees(i.securityDeposit) : "Not stated"))}
            </Row>

            <Section label="Travel" span={items.length + 1} />
            <Row label="Straight-line distance" best={best(items.map((i) => i.straightLineKm), "min")} bestLabel="Nearest">
              {items.map((i) => `${i.straightLineKm} km`)}
            </Row>
            {MODES.map((mode) => (
              <tr key={mode} className={choice === mode ? "bg-brand-50/40" : ""}>
                <th scope="row" className="px-4 py-3 font-medium text-stone-700">
                  {MODE_LABELS[mode]}
                  <span className="block text-xs font-normal text-stone-500">time · cost / month (estimated)</span>
                </th>
                {items.map((item) => {
                  const o = item.commuteOptions.find((x) => x.mode === mode);
                  const isSuggested = item.suggestedMode === mode;
                  return (
                    <td key={item.listingId} className="px-4 py-3 align-top">
                      {!o || !o.available ? (
                        <span className="text-stone-500">{o?.unavailableReason ?? "Not available"}</span>
                      ) : (
                        <details>
                          <summary className="cursor-pointer list-none hover:text-brand-800">
                            <span className="font-medium text-stone-900">≈ {o.minutes} min</span>
                            <span className="text-stone-600"> · {o.monthlyCost !== null ? `≈ ${formatRupees(o.monthlyCost)}` : "cost n/a"}</span>
                            {isSuggested && <span className="ml-1 rounded bg-brand-50 px-1 text-xs text-brand-800">suggested</span>}
                          </summary>
                          {o.trainJourney ? (
                            <div className="mt-1"><TrainRoute journey={o.trainJourney} /></div>
                          ) : (
                            <p className="mt-1 text-xs text-stone-500">{o.method}</p>
                          )}
                          <p className="mt-1 text-xs text-stone-500">{o.costNote}</p>
                        </details>
                      )}
                    </td>
                  );
                })}
              </tr>
            ))}
            <tr className="bg-stone-50">
              <th scope="row" className="px-4 py-3 font-semibold text-stone-900">
                Estimated total / month
                <span className="block text-xs font-normal text-stone-500">rent + compulsory charges + travel</span>
              </th>
              {items.map((item, index) => {
                const option = chosenOption(item, choice);
                const t = totals[index];
                return (
                  <td key={item.listingId} className="px-4 py-3 align-top">
                    {t !== null ? (
                      <>
                        <span className="text-lg font-semibold text-stone-900">≈ {formatRupees(t)}</span>
                        {best(totals, "min").has(index) && <BestPill label="Lowest total" />}
                        <span className="block text-xs text-stone-500">with {MODE_LABELS[option!.mode as keyof typeof MODE_LABELS].toLowerCase()}</span>
                      </>
                    ) : (
                      <span className="text-sm text-amber-800">
                        Incomplete — {option ? option.costNote : `${choice === "SUGGESTED" ? "no option" : MODE_LABELS[choice]} not available here`}
                      </span>
                    )}
                  </td>
                );
              })}
            </tr>

            <Section label="The place and trust" span={items.length + 1} />
            <Row label="Free beds (room compared)">
              {items.map((i) => {
                const rooms = extra(i)?.detail?.rooms.filter((r) => r.roomType === i.roomType) ?? [];
                if (!extra(i)?.detail) return <Loading key={i.listingId} />;
                const free = rooms.reduce((s, r) => s + r.bedsAvailable, 0);
                const all = rooms.reduce((s, r) => s + r.bedsTotal, 0);
                return <span key={i.listingId} className={free === 0 ? "text-red-700" : ""}>{free} of {all} free</span>;
              })}
            </Row>
            <Row label="Who can stay">
              {items.map((i) => (extra(i)?.detail ? GENDER_POLICY_LABELS[extra(i)!.detail!.genderPolicy] : <Loading key={i.listingId} />))}
            </Row>
            <Row label="Owner">
              {items.map((i) => {
                const d = extra(i)?.detail;
                if (!d) return <Loading key={i.listingId} />;
                return d.owner.verificationStatus === "VERIFIED"
                  ? <OwnerCheckedBadge key={i.listingId} status="VERIFIED" />
                  : <span key={i.listingId} className="text-stone-500">Identity not checked</span>;
              })}
            </Row>
            <Row label="Availability">
              {items.map((i) => {
                const d = extra(i)?.detail;
                if (!d) return <Loading key={i.listingId} />;
                return (
                  <span key={i.listingId}>
                    <FreshnessNote freshness={d.freshness} />
                    <span className="block text-xs text-stone-500">Confirmed {formatDate(d.lastConfirmedAt)}</span>
                  </span>
                );
              })}
            </Row>
            <Row label="Student rating" best={best(items.map((i) => extra(i)?.reviews?.average ?? null), "max")} bestLabel="Top rated">
              {items.map((i) => {
                const r = extra(i)?.reviews;
                if (!r) return <span key={i.listingId} className="text-stone-500">No reviews yet</span>;
                return r.count === 0 || r.average === null
                  ? <span key={i.listingId} className="text-stone-500">No reviews yet</span>
                  : <span key={i.listingId}><span className="font-medium">{r.average.toFixed(1)} ★</span> <span className="text-stone-500">({r.count} {r.count === 1 ? "review" : "reviews"})</span></span>;
              })}
            </Row>

            {coreAmenities.length > 0 && <Section label="Amenities" span={items.length + 1} />}
            {coreAmenities.map((amenity) => (
              <Row key={amenity.code} label={amenity.name}>
                {items.map((i) => {
                  const d = extra(i)?.detail;
                  if (!d) return <Loading key={i.listingId} />;
                  const found = d.amenities.find((a) => a.code === amenity.code);
                  const answer = found?.available ?? null;
                  return answer === true
                    ? (
                        <span key={i.listingId}>
                          <span className="font-medium text-brand-700">✓ Yes</span>
                          {found?.note && <span className="block text-xs text-amber-800">{found.note}</span>}
                        </span>
                      )
                    : answer === false
                      ? <span key={i.listingId} className="text-stone-500">✗ No</span>
                      : <span key={i.listingId} className="text-stone-400">Not specified</span>;
                })}
              </Row>
            ))}
          </tbody>
        </table>
      </section>

      <section className="space-y-2 text-xs text-stone-500">
        <p>
          <strong className="text-stone-700">How these estimates are made.</strong> Road distance is the straight line × 1.3. Walking 4.5 km/h;
          auto-rickshaw 18 km/h + 5 min waiting; BEST bus 13 km/h + 10 min waiting (assumes a direct route; check before relying on it);
          local train: walk to the nearest station, about 8 min wait, rail at 30 km/h, walk from the station nearest your college.
          These are assumptions, not timetables.
        </p>
        <p>
          <strong className="text-stone-700">Fare sources.</strong>{" "}
          {sources.map((f, i) => (
            <span key={f.sourceName}>
              {i > 0 && "; "}
              {f.sourceUrl ? <a href={f.sourceUrl} target="_blank" rel="noopener noreferrer" className="underline">{f.sourceName}</a> : f.sourceName} (from {formatDate(f.effectiveFrom)})
            </span>
          ))}
          {fares.every((f) => f.mode !== "LOCAL_TRAIN") && ". Local-train pass prices have not been entered yet, so train costs show as not available."}
        </p>
        <p>Station locations © OpenStreetMap contributors (ODbL).</p>
      </section>
    </div>
  );
}

function Section({ label, span }: { label: string; span: number }) {
  return (
    <tr className="bg-brand-50/60">
      <th scope="colgroup" colSpan={span} className="px-4 py-2 text-xs font-semibold text-brand-900">{label}</th>
    </tr>
  );
}

function Row({ label, children, best: bestSet, bestLabel }: { label: string; children: ReactNode[]; best?: Set<number>; bestLabel?: string }) {
  return (
    <tr className="hover:bg-stone-50/70">
      <th scope="row" className="px-4 py-3 font-medium text-stone-700">{label}</th>
      {children.map((c, i) => (
        <td key={i} className={`px-4 py-3 text-stone-800 ${bestSet?.has(i) ? "bg-brand-50" : ""}`}>
          {c}
          {bestSet?.has(i) && bestLabel && <BestPill label={bestLabel} />}
        </td>
      ))}
    </tr>
  );
}

function BestValueBadge() {
  return (
    <span className="pop-in inline-block rounded bg-brand-700 px-1.5 py-0.5 text-xs font-semibold text-white" title="No other listing in this comparison is both cheaper and quicker to reach (Pareto frontier).">
      Best value
    </span>
  );
}

function BestPill({ label }: { label: string }) {
  return <span className="pop-in ml-1.5 inline-block rounded-full bg-brand-700 px-2 py-0.5 text-xs font-semibold text-white">{label}</span>;
}

function Loading() {
  return <span className="inline-block h-3 w-16 animate-pulse rounded bg-stone-200" aria-label="Loading" />;
}

function ScoreCell({ extra }: { extra: Extra | undefined }) {
  if (!extra) return <Loading />;
  if (extra.needsPreferences) {
    return <Link href="/student/preferences" className="text-brand-700 underline underline-offset-4">Set preferences to see it</Link>;
  }
  const s = extra.score;
  if (!s) return <span className="text-stone-500">Not available</span>;
  if (!s.eligible || s.totalScore === null) return <span className="text-amber-800">Not recommended for you</span>;
  const colour = s.totalScore >= 85 ? "bg-brand-700" : s.totalScore >= 70 ? "bg-brand-600" : s.totalScore >= 50 ? "bg-amber-600" : "bg-stone-500";
  return (
    <span className="inline-flex items-center gap-2">
      <span className={`pop-in inline-flex h-9 w-9 items-center justify-center rounded-full text-sm font-bold text-white ${colour}`}>{s.totalScore}</span>
      <span className="text-stone-700">{s.band}</span>
    </span>
  );
}
