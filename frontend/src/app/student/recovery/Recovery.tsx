"use client";

import { ListingPhoto } from "@/components/ListingMedia";
import Link from "next/link";
import { useEffect, useState } from "react";
import { ExceptionBadges } from "@/components/AmenityExceptions";
import { FormMessage, SelectField } from "@/components/form";
import { SampleBadge } from "@/components/TrustBadges";
import { api, errorMessage } from "@/lib/api";
import { formatDate, formatRupees, GENDER_POLICY_LABELS, PROPERTY_TYPE_LABELS } from "@/lib/listingLabels";
import type { ListingCard } from "@/lib/types";
import RoommateHub from "../roommates/RoommateHub";

const stages = { SEARCHING: "Searching", CONTACTED: "Contacted providers", ARRANGED: "Stay arranged", MOVED: "Moved in" };
const modes = { stays: "Short stays", pg: "Hostels & PGs", people: "Roommates" };
type Plan = { deadline: string; stayDays: number; stage: keyof typeof stages };
const endpoint = "/api/v1/student/recovery";

// Use the local calendar day, then subtract date-only values to avoid DST and midnight offsets.
function localDay(offset = 0) {
  const now = new Date();
  return new Date(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate() + offset)).toISOString().slice(0, 10);
}

export default function Recovery() {
  const [mode, setMode] = useState<keyof typeof modes>("stays");
  const [plan, setPlan] = useState<Plan | null>(null);
  const [today, setToday] = useState("");
  const [status, setStatus] = useState("");
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const [stays, setStays] = useState<ListingCard[] | null>(null);
  const [stayError, setStayError] = useState("");
  const [query, setQuery] = useState("");
  const [rent, setRent] = useState("");

  useEffect(() => {
    let active = true;
    const timer = setInterval(() => setToday(localDay()), 30000);
    api<Plan | undefined>(endpoint).then((saved) => {
      if (!active) return;
      setToday(localDay());
      setPlan(saved ?? { deadline: localDay(15), stayDays: 15, stage: "SEARCHING" });
      setStatus(saved ? "Plan saved" : "15-day notice · Edit and save your plan");
    }).catch((e) => { if (active) setError(errorMessage(e)); });
    api<ListingCard[]>(endpoint + "/stays").then((items) => { if (active) setStays(items); })
      .catch((e) => { if (active) setStayError(errorMessage(e)); });
    return () => { active = false; clearInterval(timer); };
  }, []);

  function update(patch: Partial<Plan>) {
    if (plan) setPlan({ ...plan, ...patch });
    setStatus("Unsaved changes");
    setError("");
  }

  async function save() {
    if (!plan || saving) return;
    setSaving(true);
    setStatus("");
    setError("");
    try {
      await api(endpoint, { method: "PUT", json: plan });
      setStatus("Plan saved");
    } catch (e) {
      setStatus("Unsaved changes");
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  }

  const days = plan?.deadline ? (Date.parse(plan.deadline) - Date.parse(today)) / 86400000 : null;
  const countdown = days === null ? "Choose a deadline" : days === 0 ? "Moving out today"
    : Math.abs(days) + (Math.abs(days) === 1 ? " day" : " days") + (days > 0 ? " left" : " overdue");
  const duration = plan?.stayDays ?? 15;
  const results = (stays ?? []).filter((l) => {
    if (mode === "pg" && l.propertyType !== "HOSTEL" && l.propertyType !== "PG") return false;
    if (l.minimumStayDays === null ? mode !== "pg" : l.minimumStayDays > duration) return false;
    return (!rent || l.fromRent <= Number(rent)) &&
      [l.title, l.locality].join(" ").toLowerCase().includes(query.trim().toLowerCase());
  }).sort((a, b) => Number(a.sampleData) - Number(b.sampleData) ||
    Number(a.minimumStayDays === null) - Number(b.minimumStayDays === null));

  return (
    <div className="space-y-6">
      <div>
        <Link href="/student" className="text-sm text-teal-800">← Dashboard</Link>
        <h1 className="mt-2 text-2xl font-semibold">Find a temporary stay</h1>
        <p className="mt-1 text-slate-600">Plan a temporary stay while you look for a permanent home.</p>
      </div>
      {plan && (
        <form className="overflow-hidden rounded-3xl border border-teal-900/10 bg-white" onSubmit={(e) => { e.preventDefault(); save(); }}>
          <div className="bg-teal-900 p-5 text-white">
            <p className="text-xs font-semibold uppercase tracking-widest text-teal-200">Move-out deadline</p>
            <div className="mt-2 flex flex-wrap items-center justify-between gap-2">
              <strong className="text-3xl">{plan.stage === "MOVED" ? "Moved in" : countdown}</strong>
              <span className="rounded-full bg-white/15 px-3 py-1 text-sm">{stages[plan.stage]}</span>
            </div>
            <div className="mt-4 flex gap-1.5" aria-hidden="true">
              {Object.keys(stages).map((s, i) => <span key={s} className={"h-1.5 flex-1 rounded-full " +
                (i <= Object.keys(stages).indexOf(plan.stage) ? "bg-teal-200" : "bg-white/20")} />)}
            </div>
          </div>
          <fieldset disabled={saving} className="grid gap-3 p-5 sm:grid-cols-3">
            <label className="text-sm font-medium">Move out by
              <input type="date" required value={plan.deadline} onChange={(e) => update({ deadline: e.target.value })}
                className="mt-1 block w-full rounded-xl border border-slate-300 px-3" />
            </label>
            <SelectField label="Temporary stay" value={String(duration)} onChange={(v) => update({ stayDays: Number(v) })}
              options={Array.from({ length: 16 }, (_, i) => ({ value: String(i + 15), label: (i + 15) + " days" }))} />
            <SelectField label="Progress" value={plan.stage} onChange={(v) => update({ stage: v as Plan["stage"] })}
              options={Object.entries(stages).map(([value, label]) => ({ value, label }))} />
            <div className="flex flex-wrap items-center gap-3 sm:col-span-3">
              <button className="rounded-xl bg-teal-700 px-5 text-sm font-semibold text-white">{saving ? "Saving…" : "Save plan"}</button>
              <button type="button" onClick={() => update({ deadline: localDay(15), stage: "SEARCHING" })}
                className="text-sm font-medium text-teal-800">15 days from today</button>
              <span role="status" className="text-xs text-slate-600">{status}</span>
            </div>
          </fieldset>
        </form>
      )}
      {error && <FormMessage kind="error">{error}</FormMessage>}
      <div>
        <h2 className="text-xl font-semibold">Find an interim stay</h2>
        <div className="mt-3 flex flex-wrap gap-2">
          {(Object.keys(modes) as (keyof typeof modes)[]).map((key) => (
            <button key={key} aria-pressed={mode === key} onClick={() => setMode(key)}
              className="rounded-full border border-teal-800/20 bg-white px-3 text-sm font-medium aria-pressed:bg-teal-700 aria-pressed:text-white">{modes[key]}</button>
          ))}
        </div>
      </div>
      {mode === "people" ? <RoommateHub interimOnly /> : (
        <>
          <div className="grid gap-3 sm:grid-cols-2">
            <label className="text-sm font-medium">Area or property
              <input type="search" value={query} onChange={(e) => setQuery(e.target.value)} placeholder="e.g. Matunga" className="mt-1 block w-full border border-slate-300 bg-white px-3" />
            </label>
            <label className="text-sm font-medium">Maximum monthly rent (₹)
              <input type="number" min="0" value={rent} onChange={(e) => setRent(e.target.value)} placeholder="Any" className="mt-1 block w-full border border-slate-300 bg-white px-3" />
            </label>
          </div>
          <p className="text-sm text-slate-600">Showing reported vacancies for a {duration}-day search. {mode === "pg" && "Includes properties that haven’t specified short-stay terms. "}
            Message the owner to confirm dates, deposit and total price. Sample listings are for demonstration only.</p>
          {stayError ? <FormMessage kind="error">{stayError}</FormMessage> : !stays ? <p>Checking vacancies…</p> :
            !results.length ? <p>No matching vacancies. Try another area, hostels or interim roommates.</p> : (
              <ul className="grid gap-4 sm:grid-cols-2">
                {results.map((l) => (
                  <li key={l.id} className="flex flex-col gap-2 rounded-lg border border-slate-200 bg-white p-5">
                    <ListingPhoto src={l.coverImageUrl} className="mb-2" />
                    <div className="flex flex-wrap items-center gap-2 text-xs font-semibold">
                      {l.sampleData && <SampleBadge />}
                      {l.minimumStayDays === null ? <span className="text-amber-800">Ask about temporary stays</span>
                        : <span className="text-teal-800">From {l.minimumStayDays} days</span>}
                    </div>
                    <h3 className="font-semibold">{l.title}</h3>
                    <p className="text-sm text-slate-600">{l.locality} · {PROPERTY_TYPE_LABELS[l.propertyType]} · {GENDER_POLICY_LABELS[l.genderPolicy]}</p>
                    <p className="text-sm">{l.bedsAvailable} {l.bedsAvailable === 1 ? "bed" : "beds"} free · From {formatRupees(l.fromRent)}/month</p>
                    <p className={l.freshness === "STALE" ? "text-xs text-amber-800" : "text-xs text-slate-500"}>
                      {l.freshness === "STALE" && "Possibly outdated · "}Last confirmed {l.lastConfirmedAt ? formatDate(l.lastConfirmedAt) : "unknown"}
                    </p>
                    <ExceptionBadges value={l.amenityExceptions} />
                    <Link className="mt-auto flex min-h-11 items-center justify-center rounded-xl bg-teal-50 text-sm font-semibold text-teal-800" href={"/listings/" + l.id}>View stay & message owner →</Link>
                  </li>
                ))}
              </ul>
            )}
        </>
      )}
    </div>
  );
}
