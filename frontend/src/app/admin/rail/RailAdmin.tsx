"use client";

import { useEffect, useState, type FormEvent } from "react";
import { FormMessage, SelectField, SubmitButton, TextField } from "@/components/form";
import { toast } from "@/components/Toast";
import { api, errorMessage } from "@/lib/api";
import type { RailAdmin as RailAdminView } from "@/lib/types";

/**
 * B9: the local-train planner's assumptions. Every time here is an estimate until someone measures it;
 * a measured time for a stretch of track replaces the estimate on every line that uses it.
 */
export default function RailAdmin() {
  const [view, setView] = useState<RailAdminView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [lineCode, setLineCode] = useState("WESTERN");

  useEffect(() => {
    api<RailAdminView>("/api/v1/admin/rail").then(setView).catch((e) => setError(errorMessage(e)));
  }, []);

  async function send(path: string, json: unknown, done: string) {
    try {
      setView(await api<RailAdminView>(path, { method: "PUT", json }));
      setError(null);
      toast(done);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  if (!view) return error ? <FormMessage kind="error">{error}</FormMessage> : <p className="text-stone-600">Loading…</p>;
  const line = view.lines.find((l) => l.code === lineCode) ?? view.lines[0];

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold text-stone-900">Train times</h1>
        <p className="mt-1 max-w-3xl text-stone-600">
          How the local-train planner estimates journeys. Until a time is measured, each stop takes the line&apos;s minutes
          per stop (or longer for long gaps, at most 45 km/h). Enter a measured time from a real trip to replace the estimate.
          Station data © OpenStreetMap contributors.
        </p>
      </div>
      {error && <FormMessage kind="error">{error}</FormMessage>}

      <SettingsForm key={JSON.stringify(view.settings)} view={view} onSave={(body) => send("/api/v1/admin/rail/settings", body, "Planner settings saved.")} />

      <section className="rounded-lg border border-stone-200 bg-surface p-5">
        <div className="flex flex-wrap items-end gap-4">
          <div className="min-w-64">
            <SelectField label="Line" value={line.code} onChange={setLineCode}
              options={view.lines.map((l) => ({ value: l.code, label: `${l.name}: ${l.stops[0].station} – ${l.stops[l.stops.length - 1].station}` }))} />
          </div>
          <LineMinutes key={`${line.code}-${line.minutesPerStop}`} minutes={line.minutesPerStop}
            onSave={(m) => send(`/api/v1/admin/rail/lines/${line.code}`, { minutesPerStop: m }, "Minutes per stop saved.")} />
        </div>
        <table className="mt-5 w-full text-sm">
          <thead>
            <tr className="border-b border-stone-200 text-left text-stone-500">
              <th className="py-2 font-medium">From</th>
              <th className="py-2 font-medium">To next stop</th>
              <th className="py-2 font-medium">Minutes</th>
            </tr>
          </thead>
          <tbody>
            {line.stops.slice(0, -1).map((stop, i) => {
              const next = line.stops[i + 1];
              return (
                <SegmentRow key={`${line.code}-${stop.stationId}-${stop.minutesToNext}-${stop.measured}`} from={stop.station} to={next.station}
                  minutes={stop.minutesToNext ?? 0} measured={stop.measured}
                  onSave={(m) => send("/api/v1/admin/rail/segments", { stationA: stop.stationId, stationB: next.stationId, minutes: m },
                    m === null ? "Back to the estimate." : "Measured time saved.")} />
              );
            })}
          </tbody>
        </table>
      </section>
    </div>
  );
}

function SettingsForm({ view, onSave }: { view: RailAdminView; onSave: (body: Record<string, number>) => void }) {
  const [wait, setWait] = useState(String(view.settings.firstWaitMinutes));
  const [change, setChange] = useState(String(view.settings.changeMinutes));
  const [walk, setWalk] = useState(String(view.settings.maxWalkMinutes));
  function submit(e: FormEvent) {
    e.preventDefault();
    onSave({ firstWaitMinutes: Number(wait), changeMinutes: Number(change), maxWalkMinutes: Number(walk) });
  }
  return (
    <form onSubmit={submit} className="grid gap-4 rounded-lg border border-stone-200 bg-surface p-5 sm:grid-cols-4 sm:items-end" noValidate>
      <TextField label="Wait for the first train (min)" value={wait} onChange={setWait} inputMode="numeric" />
      <TextField label="Change trains (min)" value={change} onChange={setChange} inputMode="numeric" hint="Walk to the platform and wait." />
      <TextField label="Longest walk to a station (min)" value={walk} onChange={setWalk} inputMode="numeric" />
      <SubmitButton pending={false}>Save settings</SubmitButton>
    </form>
  );
}

function LineMinutes({ minutes, onSave }: { minutes: number; onSave: (m: number) => void }) {
  const [value, setValue] = useState(String(minutes));
  return (
    <div className="flex items-end gap-2">
      <div className="w-40"><TextField label="Minutes per stop" value={value} onChange={setValue} inputMode="decimal" /></div>
      <button type="button" onClick={() => onSave(Number(value))} className="rounded-md border border-stone-300 bg-surface px-4 py-2 font-medium text-stone-800 hover:bg-stone-50">Save</button>
    </div>
  );
}

function SegmentRow({ from, to, minutes, measured, onSave }: { from: string; to: string; minutes: number; measured: boolean; onSave: (m: number | null) => void }) {
  const [value, setValue] = useState(String(minutes));
  return (
    <tr className="border-b border-stone-100">
      <td className="py-1.5 pr-3 text-stone-800">{from}</td>
      <td className="py-1.5 pr-3 text-stone-800">{to}</td>
      <td className="py-1.5">
        <div className="flex flex-wrap items-center gap-2">
          <input aria-label={`Minutes from ${from} to ${to}`} value={value} onChange={(e) => setValue(e.target.value)} inputMode="decimal"
            className="w-20 rounded-md border border-stone-300 bg-surface px-2 py-1 tabular-nums" />
          <span className={`rounded px-1.5 py-0.5 text-xs ${measured ? "bg-brand-50 text-brand-800" : "bg-stone-100 text-stone-600"}`}>{measured ? "measured" : "estimate"}</span>
          <button type="button" onClick={() => onSave(Number(value))} className="text-sm font-medium text-brand-700 underline underline-offset-4">Save</button>
          {measured && <button type="button" onClick={() => onSave(null)} className="text-sm text-stone-600 underline underline-offset-4">Use estimate</button>}
        </div>
      </td>
    </tr>
  );
}
