"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { CircleAlert, CircleCheck, OctagonAlert, TriangleAlert } from "lucide-react";
import { useEffect, useState, type FormEvent, type ReactNode } from "react";
import { FormMessage, SelectField } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";
import { optionsFrom } from "@/lib/listingLabels";
import { SLEEP_LABELS, STUDY_LABELS } from "@/lib/roommateLabels";
import type { RoommateProfile, SimHour, SimRisk, SimState, SimulationView } from "@/lib/types";

const DAYS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

const RISK: Record<SimRisk, { label: string; className: string; icon: ReactNode }> = {
  NONE: { label: "No clash", className: "border-stone-200 bg-stone-50 text-stone-700", icon: <CircleCheck className="size-4" aria-hidden="true" /> },
  LOW: { label: "Low risk", className: "border-green-200 bg-green-50 text-green-800", icon: <CircleCheck className="size-4" aria-hidden="true" /> },
  MEDIUM: { label: "Medium risk", className: "border-amber-300 bg-amber-50 text-amber-900", icon: <TriangleAlert className="size-4" aria-hidden="true" /> },
  HIGH: { label: "High risk", className: "border-red-300 bg-red-50 text-red-800", icon: <OctagonAlert className="size-4" aria-hidden="true" /> },
};

/** State colours differ mainly in lightness, so they stay apart for colour-blind readers; every cell also has a tooltip. */
const STATE: Record<SimState, { label: string; className: string }> = {
  ASLEEP: { label: "Asleep", className: "bg-indigo-900" },
  OUT: { label: "At college", className: "bg-stone-200" },
  STUDYING: { label: "Studying", className: "bg-teal-500" },
  HOME: { label: "At home", className: "bg-surface" },
  GUESTS: { label: "Guests over", className: "bg-fuchsia-600" },
  NOISY: { label: "Music or calls", className: "bg-amber-400" },
};

const WHAT_IF_KEYS = ["sleep", "study", "guests", "cleanliness"] as const;
type WhatIfKey = (typeof WHAT_IF_KEYS)[number];

export default function ConflictSimulator() {
  const params = useSearchParams();
  const router = useRouter();
  const withId = params.get("with");

  const [mine, setMine] = useState<RoommateProfile | null>(null);
  const [view, setView] = useState<SimulationView | null>(null);
  const [error, setError] = useState<{ text: string; code?: string } | null>(null);
  const [doneKey, setDoneKey] = useState<string | null>(null);

  const query = new URLSearchParams(
    WHAT_IF_KEYS.map((k) => [k, params.get(k)] as const).filter((e): e is [WhatIfKey, string] => e[1] !== null),
  ).toString();
  const loading = withId !== null && doneKey !== `${withId}?${query}`;

  useEffect(() => {
    api<RoommateProfile | undefined>("/api/v1/student/roommates/profile").then((p) => setMine(p ?? null)).catch(() => setMine(null));
  }, []);

  useEffect(() => {
    if (!withId) return;
    let cancelled = false;
    const key = `${withId}?${query}`;
    api<SimulationView>(`/api/v1/student/roommates/simulate/${encodeURIComponent(withId)}${query ? `?${query}` : ""}`)
      .then((v) => {
        if (cancelled) return;
        setView(v);
        setError(null);
      })
      .catch((e) => {
        if (cancelled) return;
        setView(null);
        setError({ text: errorMessage(e), code: e instanceof ApiError ? e.code : undefined });
      })
      .finally(() => !cancelled && setDoneKey(key));
    return () => {
      cancelled = true;
    };
  }, [withId, query]);

  if (!withId) {
    return (
      <div className="rounded-lg border border-dashed border-stone-300 bg-surface p-8 text-center">
        <h1 className="text-xl font-semibold text-stone-900">Simulate a week together</h1>
        <p className="mt-2 text-stone-600">Open a roommate match, connection or household member and choose “Simulate a week”.</p>
        <Link href="/student/roommates" className="mt-4 inline-block rounded-md bg-brand-700 px-4 py-2 font-medium text-white">Go to roommates</Link>
      </div>
    );
  }

  function applyWhatIf(values: Partial<Record<WhatIfKey, string>>) {
    const next = new URLSearchParams({ with: withId! });
    for (const k of WHAT_IF_KEYS) {
      const v = values[k];
      if (v && mine && String(mine[k === "sleep" ? "sleepSchedule" : k === "study" ? "studyEnvironment" : k]) !== v) next.set(k, v);
    }
    router.replace(`/student/roommates/simulate?${next.toString()}`, { scroll: false });
  }

  const sim = view?.simulation;
  const counts = sim ? (["HIGH", "MEDIUM", "LOW"] as SimRisk[]).map((r) => [r, sim.categories.filter((c) => c.risk === r).length] as const) : [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-stone-900">
            Simulate a week{view ? ` with ${view.other.shortName}` : ""}
          </h1>
          <p className="mt-1 text-stone-600">
            A typical week built from what you both said about your habits, hour by hour, to spot clashes before you move in.
          </p>
        </div>
        <Link href="/student/roommates" className="text-sm text-brand-700 underline underline-offset-4">Back to roommates</Link>
      </div>

      <p className="rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900">
        This is a simulation with simple, stated assumptions (listed at the bottom), not a prediction. Use it to agree on
        house rules early. Real weeks vary.
      </p>

      {error && (
        error.code === "ROOMMATE_PROFILE_REQUIRED" ? (
          <FormMessage kind="error">
            {error.text} <Link href="/student/roommates/profile" className="underline">Create my roommate profile</Link>
          </FormMessage>
        ) : <FormMessage kind="error">{error.text}</FormMessage>
      )}

      {mine && <WhatIfForm key={query} mine={mine} params={params} onApply={applyWhatIf} applied={Boolean(view?.whatIfApplied)} />}

      {loading && !sim && <p className="text-stone-600">Simulating…</p>}

      {sim && (
        <div className={`space-y-6 ${loading ? "opacity-60" : ""}`} aria-busy={loading}>
          <section aria-labelledby="summary-heading" className="rounded-lg border border-stone-200 bg-surface p-5">
            <h2 id="summary-heading" className="text-lg font-semibold text-stone-900">
              {counts.every(([, n]) => n === 0) ? "No clashes found in a typical week" :
                `${counts.reduce((s, [, n]) => s + n, 0)} things to agree on`}
            </h2>
            <div className="mt-2 flex flex-wrap gap-2 text-sm">
              {counts.filter(([, n]) => n > 0).map(([r, n]) => (
                <span key={r} className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 font-medium ${RISK[r].className}`}>
                  {RISK[r].icon} {n} {RISK[r].label.toLowerCase()}
                </span>
              ))}
            </div>
            {view.whatIfApplied && (
              <p className="mt-2 flex items-center gap-1.5 text-sm text-stone-700">
                <CircleAlert className="size-4 text-brand-700" aria-hidden="true" />
                Showing your “what if” habits. Your saved profile is unchanged.
              </p>
            )}
          </section>

          <WeekChart week={sim.week} nameA={sim.nameA} nameB={sim.nameB} />

          <section aria-labelledby="categories-heading" className="space-y-3">
            <h2 id="categories-heading" className="text-lg font-semibold text-stone-900">Likely clashes, riskiest first</h2>
            <ul className="grid gap-4 lg:grid-cols-2">
              {sim.categories.map((c) => (
                <li key={c.category} className="rounded-lg border border-stone-200 bg-surface p-4">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <h3 className="font-semibold text-stone-900">{c.label}</h3>
                    <span className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-sm font-medium ${RISK[c.risk].className}`}>
                      {RISK[c.risk].icon} {RISK[c.risk].label}
                    </span>
                  </div>
                  <p className="mt-1 text-sm text-stone-700">{c.explanation}</p>
                  {c.total > 0 && <p className="mt-1 text-xs text-stone-500">{c.total} {c.measure}</p>}
                  {c.examples.length > 0 && (
                    <ul className="mt-2 space-y-1 text-sm">
                      {c.examples.map((m) => (
                        <li key={m.when + m.text} className="flex gap-2">
                          <span className="w-28 shrink-0 font-medium tabular-nums text-stone-600">{m.when}</span>
                          <span className="text-stone-800">{m.text}</span>
                        </li>
                      ))}
                    </ul>
                  )}
                  {c.suggestion && (
                    <p className="mt-3 rounded-md bg-brand-50 px-3 py-2 text-sm text-brand-900">
                      <span className="font-medium">House rule to try: </span>{c.suggestion}
                    </p>
                  )}
                </li>
              ))}
            </ul>
          </section>

          <details className="rounded-lg border border-stone-200 bg-surface p-4 text-sm">
            <summary className="cursor-pointer font-medium text-stone-900">How the week is simulated</summary>
            <ul className="mt-2 list-disc space-y-1 pl-5 text-stone-700">
              {sim.assumptions.map((a) => <li key={a}>{a}</li>)}
              <li>An hour where one of you is up while the other sleeps counts 1; noise or guests while the other sleeps or studies counts 3.</li>
            </ul>
          </details>
        </div>
      )}
    </div>
  );
}

function WhatIfForm({ mine, params, onApply, applied }: {
  mine: RoommateProfile;
  params: { get(name: string): string | null };
  onApply: (values: Partial<Record<WhatIfKey, string>>) => void;
  applied: boolean;
}) {
  const [values, setValues] = useState<Record<WhatIfKey, string>>({
    sleep: params.get("sleep") ?? mine.sleepSchedule,
    study: params.get("study") ?? mine.studyEnvironment,
    guests: params.get("guests") ?? String(mine.guests),
    cleanliness: params.get("cleanliness") ?? String(mine.cleanliness),
  });
  const set = (k: WhatIfKey) => (v: string) => setValues({ ...values, [k]: v });
  const scale = [1, 2, 3, 4, 5].map((n) => ({ value: String(n), label: `${n} of 5` }));

  function submit(e: FormEvent) {
    e.preventDefault();
    onApply(values);
  }

  return (
    <form onSubmit={submit} className="rounded-lg border border-stone-200 bg-surface p-4">
      <h2 className="text-base font-semibold text-stone-900">What if I changed…</h2>
      <p className="text-sm text-stone-600">Try different habits for yourself. Nothing is saved.</p>
      <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-[1fr_1fr_10rem_10rem_auto] lg:items-end">
        <SelectField label="My sleep" value={values.sleep} onChange={set("sleep")} options={optionsFrom(SLEEP_LABELS)} />
        <SelectField label="How I study" value={values.study} onChange={set("study")} options={optionsFrom(STUDY_LABELS)} />
        <SelectField label="Guests" value={values.guests} onChange={set("guests")} options={scale} />
        <SelectField label="Tidiness" value={values.cleanliness} onChange={set("cleanliness")} options={scale} />
        <div className="flex gap-2">
          <button type="submit" className="rounded-md bg-brand-700 px-4 py-2 font-medium text-white">Simulate</button>
          {applied && (
            <button type="button" onClick={() => onApply({})} className="rounded-md border border-stone-300 px-4 py-2">Reset</button>
          )}
        </div>
      </div>
    </form>
  );
}

function hh(hour: number) {
  return `${String(hour).padStart(2, "0")}:00`;
}

function cellTitle(h: SimHour, nameA: string, nameB: string) {
  const base = `${DAYS[h.day]} ${hh(h.hour)}. ${nameA}: ${STATE[h.a].label.toLowerCase()}; ${nameB}: ${STATE[h.b].label.toLowerCase()}.`;
  return h.clash ? `${base} ${h.severe ? "Serious" : "Mild"} clash.` : base;
}

/** Each day: one lane per person, then a clash lane (light red = mild, dark red = serious). */
function WeekChart({ week, nameA, nameB }: { week: SimHour[]; nameA: string; nameB: string }) {
  const byDay = DAYS.map((_, d) => week.filter((h) => h.day === d));
  const clashHours = week.filter((h) => h.clash).length;
  return (
    <section aria-labelledby="week-heading" className="rounded-lg border border-stone-200 bg-surface p-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 id="week-heading" className="text-lg font-semibold text-stone-900">Your simulated week</h2>
          <p className="text-sm text-stone-600">{clashHours} of 168 hours clash. Hover over an hour for details.</p>
        </div>
        <ul className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-stone-700" aria-label="Legend">
          {(Object.keys(STATE) as SimState[]).map((s) => (
            <li key={s} className="flex items-center gap-1.5">
              <span className={`inline-block size-3 rounded-sm border border-stone-300 ${STATE[s].className}`} aria-hidden="true" />
              {STATE[s].label}
            </li>
          ))}
          <li className="flex items-center gap-1.5"><span className="inline-block size-3 rounded-sm bg-red-200" aria-hidden="true" />Mild clash</li>
          <li className="flex items-center gap-1.5"><span className="inline-block size-3 rounded-sm bg-red-700" aria-hidden="true" />Serious clash</li>
        </ul>
      </div>

      <div className="mt-4 overflow-x-auto">
        <div className="min-w-[46rem]" role="img" aria-label={`Simulated week for ${nameA} and ${nameB}: ${clashHours} clash hours. The list below describes each clash.`}>
          <div className="grid grid-cols-[6.5rem_repeat(24,minmax(0,1fr))] gap-px text-xs text-stone-500">
            <span />
            {Array.from({ length: 24 }, (_, h) => (
              <span key={h} className="text-center tabular-nums">{h % 3 === 0 ? hh(h).slice(0, 2) : ""}</span>
            ))}
          </div>
          {byDay.map((hours, d) => (
            <div key={d} className="mt-2">
              {([["a", nameA], ["b", nameB]] as const).map(([lane, name]) => (
                <div key={lane} className="grid grid-cols-[6.5rem_repeat(24,minmax(0,1fr))] gap-px">
                  <span className="truncate pr-2 text-xs text-stone-700">{lane === "a" ? <strong className="font-semibold">{DAYS[d]}</strong> : null} {name}</span>
                  {hours.map((h) => (
                    <span key={h.hour} title={cellTitle(h, nameA, nameB)} className={`h-4 border border-stone-200 first-of-type:rounded-l ${STATE[h[lane]].className}`} />
                  ))}
                </div>
              ))}
              <div className="grid grid-cols-[6.5rem_repeat(24,minmax(0,1fr))] gap-px">
                <span className="text-xs text-stone-500">clash</span>
                {hours.map((h) => (
                  <span key={h.hour} title={cellTitle(h, nameA, nameB)}
                    className={`h-2 rounded-sm ${h.clash ? (h.severe ? "bg-red-700" : "bg-red-200") : "bg-transparent"}`} />
                ))}
              </div>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
