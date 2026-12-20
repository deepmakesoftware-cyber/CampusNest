"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { toast } from "@/components/Toast";
import { SampleBadge } from "@/components/TrustBadges";
import { FormMessage, SubmitButton, TextField } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";
import { GENDER_POLICY_LABELS, ROOM_TYPE_LABELS, formatRupees } from "@/lib/listingLabels";
import type { GapStayOption, GapStayPlan } from "@/lib/types";

/** Today in the browser's time zone as YYYY-MM-DD (the format of <input type="date">). */
const todayIso = () => new Date().toLocaleDateString("en-CA");

/** "Sun, 20 Dec" from YYYY-MM-DD, read as a calendar date (no time-zone shift). */
function day(iso: string): string {
  const [y, m, d] = iso.split("-").map(Number);
  return new Date(y, m - 1, d).toLocaleDateString("en-IN", { weekday: "short", day: "numeric", month: "short", year: "numeric" });
}

export default function GapStayPlanner() {
  const params = useSearchParams();
  const router = useRouter();
  const listingId = params.get("listingId");
  const roomId = params.get("roomId");
  const arriveParam = params.get("arriveOn");
  const moveInParam = params.get("moveInOn");

  const [arriveOn, setArriveOn] = useState(arriveParam ?? todayIso());
  const [moveInOn, setMoveInOn] = useState(moveInParam ?? "");
  const [plan, setPlan] = useState<GapStayPlan | null>(null);
  /** The query whose answer is shown; while it differs from the current query, a request is in flight. */
  const [doneKey, setDoneKey] = useState<string | null>(null);
  const [error, setError] = useState<{ text: string; code?: string; fields: Record<string, string> } | null>(null);

  const canPlan = Boolean(listingId || moveInParam);
  const query = new URLSearchParams(
    Object.entries({ listingId, roomId, arriveOn: arriveParam, moveInOn: moveInParam }).filter((e): e is [string, string] => e[1] !== null),
  ).toString();
  const loading = canPlan && doneKey !== query;

  useEffect(() => {
    if (!canPlan) return;
    let cancelled = false;
    api<GapStayPlan>(`/api/v1/student/gap-stay?${query}`)
      .then((p) => {
        if (cancelled) return;
        setPlan(p);
        setError(null);
        if (!moveInParam && p.moveInOn) setMoveInOn(p.moveInOn);
      })
      .catch((e) => {
        if (cancelled) return;
        setPlan(null);
        setError({ text: errorMessage(e), code: e instanceof ApiError ? e.code : undefined, fields: e instanceof ApiError ? e.fields : {} });
      })
      .finally(() => !cancelled && setDoneKey(query));
    return () => {
      cancelled = true;
    };
  }, [canPlan, query, moveInParam]);

  function submit(event: FormEvent) {
    event.preventDefault();
    const q = new URLSearchParams();
    if (listingId) q.set("listingId", listingId);
    if (roomId) q.set("roomId", roomId);
    if (arriveOn) q.set("arriveOn", arriveOn);
    if (moveInOn) q.set("moveInOn", moveInOn);
    router.replace(`/student/gap-stay?${q}`);
  }

  const target = plan?.target;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-semibold text-stone-900">Where to stay until your room is free</h1>
        <p className="mt-2 max-w-3xl text-stone-600">
          Found a place, but the bed is free only in a couple of weeks? Enter when you arrive and when you can move in.
          CampusNest lists places whose owners take short stays, with the total for exactly those nights.
        </p>
      </div>

      <form onSubmit={submit} noValidate className="rounded-lg border border-stone-200 bg-surface p-5">
        {target && (
          <p className="mb-4 text-sm text-stone-700">
            Waiting for{" "}
            <Link href={`/listings/${target.listingId}`} className="font-medium text-brand-700 underline underline-offset-4">{target.title}</Link>
            {target.locality && `, ${target.locality}`} · {ROOM_TYPE_LABELS[target.roomType]}
            {target.nextFreeOn ? ` · owner says the next bed is free on ${day(target.nextFreeOn)}` : " · the owner has not said when a bed will be free"}
          </p>
        )}
        <div className="grid items-start gap-4 sm:grid-cols-[1fr_1fr_auto]">
          <TextField label="I arrive on" type="date" value={arriveOn} onChange={setArriveOn} min={todayIso()} error={error?.fields.arriveOn} />
          <TextField
            label="I can move in on"
            type="date"
            value={moveInOn}
            onChange={setMoveInOn}
            min={arriveOn || todayIso()}
            error={error?.fields.moveInOn}
            hint={target?.nextFreeOn ? "From the owner. Change it if they told you a different date." : "Ask the owner when a bed will be free."}
          />
          <div className="sm:pt-6">
            <SubmitButton pending={loading}>Find short stays</SubmitButton>
          </div>
        </div>
      </form>

      {error && !error.fields.arriveOn && !error.fields.moveInOn && (
        <div className="space-y-2">
          <FormMessage kind="error">{error.text}</FormMessage>
          {error.code === "COLLEGE_REQUIRED" && <Link href="/account" className="text-brand-700 underline underline-offset-4">Add your college</Link>}
        </div>
      )}

      {plan?.noGapNeeded && target && (
        <FormMessage kind="success">
          Good news: {ROOM_TYPE_LABELS[target.roomType]} at {target.title} has {target.bedsAvailable} free{" "}
          {target.bedsAvailable === 1 ? "bed" : "beds"} now, so you do not need a gap stay. Contact the owner to book it.
        </FormMessage>
      )}

      {plan && !plan.noGapNeeded && plan.moveInOn && (
        <section className="space-y-4">
          <div className="rounded-lg border border-brand-200 bg-brand-50 p-4 text-brand-950">
            <p className="text-lg font-semibold">
              {plan.nights} {plan.nights === 1 ? "night" : "nights"} to cover: {day(plan.arriveOn)} → {day(plan.moveInOn)}
            </p>
            <p className="mt-1 text-sm">
              {plan.options.length === 0
                ? "No short stay fits these dates yet."
                : `${plan.options.length} ${plan.options.length === 1 ? "place takes" : "places take"} short stays for these dates. Totals are the owner's nightly rate × your nights; confirm with the owner before you travel.`}
            </p>
          </div>

          {Object.keys(plan.excludedByReason).length > 0 && (
            <p className="text-sm text-stone-600">
              Not shown: {Object.entries(plan.excludedByReason).map(([reason, n]) => `${n} × ${reason.toLowerCase()}`).join("; ")}.
            </p>
          )}

          {plan.options.length === 0 ? (
            <div className="rounded-lg border border-dashed border-stone-300 bg-surface p-6 text-stone-700">
              <p className="font-medium">What you can do</p>
              <ul className="mt-2 list-disc space-y-1 pl-5 text-sm">
                {target && <li>Ask the owner of {target.title} if they can hold the bed, or have a free bed in another room type until then.</li>}
                <li>Try a later arrival date: some places need a minimum number of nights.</li>
                <li>For more than a few weeks, a normal monthly room may cost less; see <Link href="/student/recommendations" className="text-brand-700 underline underline-offset-4">your recommendations</Link>.</li>
              </ul>
            </div>
          ) : (
            <ul className="space-y-3">
              {plan.options.map((o) => (
                <OptionCard key={o.listingId} option={o} plan={plan} />
              ))}
            </ul>
          )}
        </section>
      )}

      {!canPlan && (
        <p className="text-sm text-stone-600">
          Tip: on a listing page, a full room shows “Where to stay until then?”; it opens this planner with the owner’s date filled in.
        </p>
      )}
    </div>
  );
}

function OptionCard({ option: o, plan }: { option: GapStayOption; plan: GapStayPlan }) {
  const [asking, setAsking] = useState(false);
  const [text, setText] = useState(
    `Hi, I need a short stay from ${day(plan.arriveOn)} to ${day(plan.moveInOn!)} (${plan.nights} ${plan.nights === 1 ? "night" : "nights"}) ` +
      `while I wait for a room elsewhere. Is a bed free for those dates at ${formatRupees(o.nightlyRate)} per night?`,
  );
  const [pending, setPending] = useState(false);
  const [sentTo, setSentTo] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function send(event: FormEvent) {
    event.preventDefault();
    setPending(true);
    setError(null);
    try {
      const thread = await api<{ id: number }>("/api/v1/student/enquiries", { method: "POST", json: { listingId: o.listingId, message: text } });
      setSentTo(thread.id);
      setAsking(false);
      toast("Message sent to the owner", "success");
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setPending(false);
    }
  }

  return (
    <li className="card-hover rounded-lg border border-stone-200 bg-surface p-5">
      <div className="grid items-start gap-4 sm:grid-cols-[1fr_auto]">
        <div className="min-w-0 space-y-1">
          <div className="flex flex-wrap items-center gap-2">
            <Link href={`/listings/${o.listingId}`} className="text-lg font-semibold text-stone-900 hover:text-brand-800">{o.title}</Link>
            {o.sampleData && <SampleBadge />}
            {o.cheapest && <span className="rounded bg-brand-700 px-1.5 py-0.5 text-xs font-semibold text-white">Cheapest</span>}
            {o.quickest && <span className="rounded bg-sky-700 px-1.5 py-0.5 text-xs font-semibold text-white">Quickest to {plan.collegeShortName}</span>}
          </div>
          <p className="text-sm text-stone-600">
            {o.locality} · {GENDER_POLICY_LABELS[o.genderPolicy]} · free now: {o.freeRoomTypes.map((t) => ROOM_TYPE_LABELS[t]).join(", ")}
          </p>
          <p className="text-sm text-stone-700">
            {o.commuteMinutes !== null ? `About ${o.commuteMinutes} min to ${plan.collegeShortName}` : "Commute not known"}
            {o.kmToTarget !== null && plan.target && (o.kmToTarget === 0
              ? ` · same place as ${plan.target.title}: no move later`
              : ` · ${o.kmToTarget} km from ${plan.target.title} (for moving your things)`)}
          </p>
          <p className="text-xs text-stone-500">Minimum stay {o.minNights} {o.minNights === 1 ? "night" : "nights"}{o.commuteMethod && ` · ${o.commuteMethod}`}</p>
        </div>
        <div className="sm:text-right">
          <p className="text-2xl font-semibold text-stone-900">{formatRupees(o.totalCost)}</p>
          <p className="text-sm text-stone-600">{formatRupees(o.nightlyRate)} × {o.nights} {o.nights === 1 ? "night" : "nights"}</p>
        </div>
      </div>

      {sentTo !== null ? (
        <p className="mt-3 text-sm text-emerald-800">
          Sent. <Link href={`/messages/${sentTo}`} className="underline underline-offset-4">Open the conversation</Link>
        </p>
      ) : asking ? (
        <form onSubmit={send} className="mt-3 space-y-2" noValidate>
          <label className="block text-sm font-medium text-stone-800" htmlFor={`ask-${o.listingId}`}>Message to the owner</label>
          <textarea
            id={`ask-${o.listingId}`}
            value={text}
            onChange={(e) => setText(e.target.value)}
            maxLength={2000}
            rows={3}
            className="w-full rounded-md border border-stone-300 px-3 py-2 text-sm"
          />
          {error && <FormMessage kind="error">{error}</FormMessage>}
          <div className="flex gap-2">
            <SubmitButton pending={pending}>Send</SubmitButton>
            <button type="button" onClick={() => setAsking(false)} className="rounded-md border border-stone-300 px-3 py-1.5 text-sm">Cancel</button>
          </div>
        </form>
      ) : (
        <button type="button" onClick={() => setAsking(true)} className="mt-3 rounded-md border border-brand-700 px-3 py-1.5 text-sm font-medium text-brand-800 hover:bg-brand-50">
          Ask about a short stay
        </button>
      )}
    </li>
  );
}
