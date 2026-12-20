"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useEffect, useMemo, useState, type FormEvent } from "react";
import ReportButton from "@/components/ReportButton";
import { ScoreBadge } from "@/components/ScoreBreakdown";
import { toast } from "@/components/Toast";
import { SampleBadge } from "@/components/TrustBadges";
import { FormMessage, SubmitButton } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";
import { ROOM_TYPE_LABELS, formatDate, formatRupees } from "@/lib/listingLabels";
import type { RecoveryAlert, RecoveryAlternatives, UrgentSendResult } from "@/lib/types";

const MAX_MESSAGES = 5;
const todayIso = () => new Date().toLocaleDateString("en-CA");
const inDaysIso = (n: number) => new Date(Date.now() + n * 86_400_000).toLocaleDateString("en-CA");

const REASONS = [
  { value: "FULL", label: "It is full, or the owner cancelled" },
  { value: "NOT_AS_DESCRIBED", label: "It was not as described" },
  { value: "UNSAFE", label: "I felt unsafe, or was asked for money unfairly" },
  { value: "LEAVING", label: "I have to leave where I live now" },
] as const;
type Reason = (typeof REASONS)[number]["value"];

type Sort = "MATCH" | "NEAR" | "CHEAP";

export default function RecoveryCenter() {
  const params = useSearchParams();
  const [alerts, setAlerts] = useState<RecoveryAlert[] | null>(null);
  const [failedId, setFailedId] = useState<string>(params.get("listingId") ?? "");
  const [reason, setReason] = useState<Reason>("FULL");
  const [neededFrom, setNeededFrom] = useState(todayIso());
  const [alternatives, setAlternatives] = useState<RecoveryAlternatives | null>(null);
  const [altError, setAltError] = useState<{ text: string; code?: string } | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    api<RecoveryAlert[]>("/api/v1/student/recovery/alerts").then(setAlerts).catch(() => setAlerts([]));
  }, []);

  async function findAlternatives(event?: FormEvent, id = failedId) {
    event?.preventDefault();
    setLoading(true);
    setAltError(null);
    try {
      const q = id ? `?failedListingId=${id}` : "";
      setAlternatives(await api<RecoveryAlternatives>(`/api/v1/student/recovery/alternatives${q}`));
      requestAnimationFrame(() => document.getElementById("alternatives")?.scrollIntoView({ behavior: "smooth", block: "start" }));
    } catch (e) {
      setAlternatives(null);
      setAltError({ text: errorMessage(e), code: e instanceof ApiError ? e.code : undefined });
    } finally {
      setLoading(false);
    }
  }

  async function dismiss(a: RecoveryAlert) {
    try {
      await api(`/api/v1/student/recovery/alerts/${a.listingId}/dismiss`, { method: "POST" });
      setAlerts((list) => list?.filter((x) => x.listingId !== a.listingId) ?? null);
      toast("Alert hidden. It comes back if the listing changes again.", "info");
    } catch (e) {
      toast(errorMessage(e), "error");
    }
  }

  const chosenAlert = alerts?.find((a) => String(a.listingId) === failedId);

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-3xl font-semibold text-stone-900">Plan B: when a place falls through</h1>
        <p className="mt-2 max-w-3xl text-stone-600">
          The owner cancelled, the room was not what you were shown, or you have to move out suddenly. Start here:
          see what changed, find similar places that are free now, and message several owners at once.
        </p>
      </div>

      <section className="rounded-lg border border-stone-200 bg-surface p-5">
        <h2 className="text-lg font-semibold text-stone-900">Changes to places you were considering</h2>
        <p className="text-sm text-stone-600">Places you saved or messaged that are now full or no longer listed.</p>
        {alerts === null ? (
          <p className="mt-3 text-stone-600">Checking…</p>
        ) : alerts.length === 0 ? (
          <p className="mt-3 text-stone-700">Nothing has changed. Every place you saved or asked about is still available.</p>
        ) : (
          <ul className="mt-3 divide-y divide-stone-100">
            {alerts.map((a) => (
              <li key={a.listingId} className="flex flex-wrap items-center justify-between gap-3 py-3">
                <div>
                  <p className="font-medium text-stone-900">
                    {a.kind === "FULL" ? <Link href={`/listings/${a.listingId}`} className="hover:text-brand-800">{a.title}</Link> : a.title}
                    {a.locality && <span className="font-normal text-stone-600"> · {a.locality}</span>}
                  </p>
                  <p className="text-sm">
                    {a.kind === "FULL" ? (
                      <span className="text-amber-800">Now full{a.nextFreeOn && ` · next bed free on ${formatDate(a.nextFreeOn)}`}</span>
                    ) : (
                      <span className="text-red-800">No longer listed</span>
                    )}
                    <span className="text-stone-500">
                      {a.since && ` · since ${formatDate(a.since)}`} · {a.saved && a.enquiryId ? "saved and messaged" : a.saved ? "you saved it" : "you messaged the owner"}
                    </span>
                  </p>
                </div>
                <div className="flex flex-wrap gap-2 text-sm">
                  <button
                    type="button"
                    onClick={() => {
                      setFailedId(String(a.listingId));
                      void findAlternatives(undefined, String(a.listingId));
                    }}
                    className="rounded-md bg-brand-700 px-3 py-1.5 font-medium text-white hover:bg-brand-800"
                  >
                    Find similar places
                  </button>
                  {a.kind === "FULL" && a.nextFreeOn && (
                    <Link href={`/student/gap-stay?listingId=${a.listingId}`} className="rounded-md border border-stone-300 px-3 py-1.5 hover:bg-stone-50">
                      Wait for it: stay elsewhere until then
                    </Link>
                  )}
                  {a.enquiryId && <Link href={`/messages/${a.enquiryId}`} className="rounded-md border border-stone-300 px-3 py-1.5 hover:bg-stone-50">Conversation</Link>}
                  <button type="button" onClick={() => dismiss(a)} className="px-2 py-1.5 text-stone-500 hover:text-stone-800">Dismiss</button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>

      <form onSubmit={findAlternatives} className="space-y-4 rounded-lg border border-stone-200 bg-surface p-5" noValidate>
        <h2 className="text-lg font-semibold text-stone-900">What happened?</h2>
        <div className="grid gap-4 md:grid-cols-2">
          <label className="block text-sm">
            <span className="font-medium text-stone-800">The place that fell through</span>
            <select value={failedId} onChange={(e) => setFailedId(e.target.value)} className="mt-1 w-full rounded-md border border-stone-300 bg-surface px-3 py-2">
              <option value="">No particular place</option>
              {alerts?.map((a) => <option key={a.listingId} value={a.listingId}>{a.title}</option>)}
              {failedId && !alerts?.some((a) => String(a.listingId) === failedId) && <option value={failedId}>Listing #{failedId}</option>}
            </select>
          </label>
          <label className="block text-sm">
            <span className="font-medium text-stone-800">I need a bed from</span>
            <input type="date" value={neededFrom} min={todayIso()} onChange={(e) => setNeededFrom(e.target.value)} className="mt-1 w-full rounded-md border border-stone-300 px-3 py-2" />
          </label>
        </div>
        <fieldset>
          <legend className="text-sm font-medium text-stone-800">Reason</legend>
          <div className="mt-2 grid gap-2 sm:grid-cols-2">
            {REASONS.map((r) => (
              <label key={r.value} className={`flex cursor-pointer items-center gap-2 rounded-md border px-3 py-2 text-sm ${reason === r.value ? "border-brand-700 bg-brand-50" : "border-stone-200"}`}>
                <input type="radio" name="reason" value={r.value} checked={reason === r.value} onChange={() => setReason(r.value)} />
                {r.label}
              </label>
            ))}
          </div>
        </fieldset>
        {(reason === "NOT_AS_DESCRIBED" || reason === "UNSAFE") && (
          <div className="rounded-md border border-amber-200 bg-amber-50 p-3 text-sm text-amber-950">
            <p>
              {reason === "UNSAFE"
                ? "If you are in danger, call 112. Do not pay any more money, and keep receipts and chat screenshots."
                : "Keep photos and messages that show the difference, and ask for any deposit back in writing."}{" "}
              Reporting the listing helps the next student: an administrator reviews every report.
            </p>
            {chosenAlert?.kind === "FULL" || (failedId && !chosenAlert) ? (
              <div className="mt-2"><ReportButton targetType="LISTING" targetId={Number(failedId)} label="Report this listing" /></div>
            ) : chosenAlert ? (
              <p className="mt-2 text-amber-900">This listing is already off CampusNest.</p>
            ) : null}
          </div>
        )}
        <div className="flex flex-wrap items-center gap-4">
          <SubmitButton pending={loading}>Show places free now</SubmitButton>
          <Link href={`/student/gap-stay?arriveOn=${neededFrom}&moveInOn=${inDaysIso(7)}`} className="text-sm text-brand-700 underline underline-offset-4">
            Need somewhere for the next few nights? Short stays
          </Link>
        </div>
      </form>

      {altError && (
        <div className="space-y-2">
          <FormMessage kind="error">{altError.text}</FormMessage>
          {altError.code === "PREFERENCES_REQUIRED" && <Link href="/student/preferences" className="text-brand-700 underline underline-offset-4">Set your preferences</Link>}
          {altError.code === "COLLEGE_REQUIRED" && <Link href="/account" className="text-brand-700 underline underline-offset-4">Add your college</Link>}
        </div>
      )}

      {alternatives && <AlternativesList data={alternatives} neededFrom={neededFrom} />}
    </div>
  );
}

function AlternativesList({ data, neededFrom }: { data: RecoveryAlternatives; neededFrom: string }) {
  const [sort, setSort] = useState<Sort>("MATCH");
  const [picked, setPicked] = useState<number[]>([]);
  const firstRoom = data.items[0]?.listing.result.bestRoomType;
  const [message, setMessage] = useState(
    `Hi, the place I had arranged has fallen through and I need ${firstRoom ? `a ${ROOM_TYPE_LABELS[firstRoom].toLowerCase()} bed` : "a bed"} from ` +
      `${new Date(neededFrom + "T00:00").toLocaleDateString("en-IN", { day: "numeric", month: "short" })}. Is one free? I can visit at short notice.`,
  );
  const [share, setShare] = useState(false);
  const [pending, setPending] = useState(false);
  const [results, setResults] = useState<UrgentSendResult[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  const items = useMemo(() => {
    const list = [...data.items];
    if (sort === "NEAR") list.sort((a, b) => (a.kmFromFailed ?? 1e9) - (b.kmFromFailed ?? 1e9));
    if (sort === "CHEAP") list.sort((a, b) => (a.listing.result.monthlyCost ?? 1e9) - (b.listing.result.monthlyCost ?? 1e9));
    return list;
  }, [data.items, sort]);

  function toggle(id: number) {
    setPicked((p) => (p.includes(id) ? p.filter((x) => x !== id) : p.length < MAX_MESSAGES ? [...p, id] : p));
  }

  async function send(event: FormEvent) {
    event.preventDefault();
    setPending(true);
    setError(null);
    try {
      const r = await api<UrgentSendResult[]>("/api/v1/student/recovery/messages", {
        method: "POST",
        json: { listingIds: picked, message, shareContact: share },
      });
      setResults(r);
      const ok = r.filter((x) => x.sent).length;
      toast(`${ok} of ${r.length} ${r.length === 1 ? "message" : "messages"} sent`, ok === r.length ? "success" : "info");
      setPicked([]);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setPending(false);
    }
  }

  const titleOf = (id: number) => data.items.find((i) => i.listing.listingId === id)?.listing.title ?? `Listing #${id}`;

  return (
    <section id="alternatives" className="scroll-mt-24 space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-2xl font-semibold text-stone-900">Places free now{data.failed && ` instead of ${data.failed.title}`}</h2>
          <p className="text-sm text-stone-600">
            From your recommendations (your budget, commute and must-haves still apply). Tick up to {MAX_MESSAGES} and send one message to all their owners.
          </p>
        </div>
        <div className="flex gap-1 text-sm" role="group" aria-label="Sort">
          {([["MATCH", "Best match"], ...(data.failed ? [["NEAR", `Closest to ${data.failed.title}`]] : []), ["CHEAP", "Cheapest"]] as [Sort, string][]).map(([v, label]) => (
            <button key={v} type="button" onClick={() => setSort(v)} aria-pressed={sort === v}
              className={`rounded-full border px-3 py-1 ${sort === v ? "border-brand-700 bg-brand-700 text-white" : "border-stone-300 bg-surface text-stone-700"}`}>
              {label}
            </button>
          ))}
        </div>
      </div>

      {items.length === 0 ? (
        <div className="rounded-lg border border-dashed border-stone-300 bg-surface p-6 text-stone-700">
          No listing fits your preferences right now. Try widening your budget or commute in{" "}
          <Link href="/student/preferences" className="text-brand-700 underline underline-offset-4">your preferences</Link>, or{" "}
          <Link href="/listings" className="text-brand-700 underline underline-offset-4">search all listings</Link>.
        </div>
      ) : (
        <ul className="space-y-2">
          {items.map(({ listing: l, kmFromFailed, costDifference, alreadyContacted, takesShortStays }) => {
            const on = picked.includes(l.listingId);
            const full = picked.length >= MAX_MESSAGES && !on;
            return (
              <li key={l.listingId} className={`flex items-center gap-4 rounded-lg border bg-surface p-4 ${on ? "border-brand-600 ring-1 ring-brand-600" : "border-stone-200"}`}>
                <input type="checkbox" checked={on} disabled={full} onChange={() => toggle(l.listingId)} className="h-5 w-5" aria-label={`Message ${l.title}`} />
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <Link href={`/listings/${l.listingId}`} className="font-semibold text-stone-900 hover:text-brand-800">{l.title}</Link>
                    {l.sampleData && <SampleBadge />}
                    {alreadyContacted && <span className="rounded bg-stone-100 px-1.5 py-0.5 text-xs text-stone-700">Already contacted</span>}
                    {takesShortStays && <span className="rounded bg-brand-50 px-1.5 py-0.5 text-xs text-brand-800">Takes short stays</span>}
                  </div>
                  <p className="text-sm text-stone-600">
                    {l.locality}
                    {l.result.bestRoomType && ` · ${ROOM_TYPE_LABELS[l.result.bestRoomType]}`}
                    {l.result.monthlyCost !== null && ` · ${formatRupees(l.result.monthlyCost)}/month`}
                    {costDifference !== null && data.failed && (
                      <span className={costDifference > 0 ? "text-amber-800" : "text-emerald-800"}>
                        {" "}({costDifference === 0 ? "same as before" : costDifference < 0 ? `${formatRupees(-costDifference)} less` : `${formatRupees(costDifference)} more`})
                      </span>
                    )}
                    {l.result.commute && ` · about ${l.result.commute.minutes} min to ${data.collegeShortName}`}
                    {kmFromFailed !== null && data.failed && ` · ${kmFromFailed} km from ${data.failed.title}`}
                  </p>
                </div>
                {l.result.totalScore !== null && l.result.band && <ScoreBadge score={l.result.totalScore} band={l.result.band} />}
              </li>
            );
          })}
        </ul>
      )}

      {items.length > 0 && (
        <form onSubmit={send} className="sticky bottom-4 space-y-3 rounded-lg border border-stone-300 bg-surface p-4 shadow-lg" noValidate>
          <label htmlFor="urgent" className="block text-sm font-medium text-stone-800">
            Message to {picked.length === 0 ? "the owners you tick" : picked.length === 1 ? titleOf(picked[0]) : `${picked.length} owners`}
          </label>
          <textarea id="urgent" value={message} onChange={(e) => setMessage(e.target.value)} rows={2} maxLength={2000} className="w-full rounded-md border border-stone-300 px-3 py-2 text-sm" />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <label className="flex items-center gap-2 text-sm text-stone-700">
              <input type="checkbox" checked={share} onChange={(e) => setShare(e.target.checked)} />
              Share my email and phone with these owners
            </label>
            <button type="submit" disabled={pending || picked.length === 0 || !message.trim()} className="rounded-md bg-brand-700 px-4 py-2 font-medium text-white hover:bg-brand-800 disabled:opacity-50">
              {pending ? "Sending…" : picked.length === 0 ? "Tick places to message" : `Message ${picked.length} ${picked.length === 1 ? "owner" : "owners"}`}
            </button>
          </div>
          {error && <FormMessage kind="error">{error}</FormMessage>}
          {results && (
            <ul className="space-y-1 text-sm">
              {results.map((r) => (
                <li key={r.listingId} className={r.sent ? "text-emerald-800" : "text-red-800"}>
                  {r.sent ? "Sent to " : "Not sent to "}
                  {r.title ?? titleOf(r.listingId)}
                  {r.sent && r.enquiryId ? <> · <Link href={`/messages/${r.enquiryId}`} className="underline underline-offset-4">open</Link></> : r.error && `: ${r.error}`}
                </li>
              ))}
            </ul>
          )}
        </form>
      )}
    </section>
  );
}
