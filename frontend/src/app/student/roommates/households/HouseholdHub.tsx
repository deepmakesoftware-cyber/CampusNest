"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import ReportButton from "@/components/ReportButton";
import { FormMessage, SelectField, TextField } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";
import { formatDate, formatRupees } from "@/lib/listingLabels";
import type {
  GroupFit,
  HouseholdInvite,
  HouseholdMatch,
  HouseholdRequestStatus,
  HouseholdView,
  MyHouseholdRequest,
} from "@/lib/types";

const BASE = "/api/v1/student/households";

type Notice = { kind: "error" | "success"; text: string } | null;

const STATUS_TEXT: Record<HouseholdRequestStatus, string> = {
  PENDING: "Waiting for the members",
  ACCEPTED: "Accepted: you joined",
  DECLINED: "Declined",
  WITHDRAWN: "Withdrawn",
  CANCELLED: "Closed (the household filled up, or you joined another)",
};

export default function HouseholdHub() {
  const [mine, setMine] = useState<HouseholdView | null | undefined>(undefined);
  const [matches, setMatches] = useState<HouseholdMatch[] | null>(null);
  const [invites, setInvites] = useState<HouseholdInvite[]>([]);
  const [myRequests, setMyRequests] = useState<MyHouseholdRequest[]>([]);
  const [needsProfile, setNeedsProfile] = useState(false);
  const [notice, setNotice] = useState<Notice>(null);

  const load = useCallback(() => {
    api<HouseholdView | undefined>(`${BASE}/mine`).then((h) => setMine(h ?? null)).catch(() => setMine(null));
    api<HouseholdMatch[]>(`${BASE}/matches`)
      .then((m) => {
        setMatches(m);
        setNeedsProfile(false);
      })
      .catch((e) => {
        if (e instanceof ApiError && e.code === "ROOMMATE_PROFILE_REQUIRED") setNeedsProfile(true);
        else setNotice({ kind: "error", text: errorMessage(e) });
        setMatches([]);
      });
    api<HouseholdInvite[]>(`${BASE}/invites`).then(setInvites).catch(() => setInvites([]));
    api<MyHouseholdRequest[]>(`${BASE}/my-requests`).then(setMyRequests).catch(() => setMyRequests([]));
  }, []);

  useEffect(load, [load]);

  /** Runs an action, shows the result and reloads everything. Returns false if it failed. */
  async function act(path: string, success: string, body?: unknown, method: "POST" | "PUT" = "POST"): Promise<boolean> {
    setNotice(null);
    try {
      await api(path, { method, json: body });
      setNotice({ kind: "success", text: success });
      load();
      return true;
    } catch (e) {
      setNotice({ kind: "error", text: errorMessage(e) });
      return false;
    }
  }

  /** Saves household details. Returns null when saved, or the field errors to show in the form. */
  async function save(method: "POST" | "PUT", body: unknown): Promise<Record<string, string> | null> {
    setNotice(null);
    try {
      await api(method === "POST" ? BASE : `${BASE}/mine`, { method, json: body });
      setNotice({ kind: "success", text: method === "POST"
        ? "Household created. Invite the people you live with from your roommate connections."
        : "Household updated." });
      load();
      return null;
    } catch (e) {
      setNotice({ kind: "error", text: errorMessage(e) });
      return e instanceof ApiError ? e.fields : {};
    }
  }

  if (needsProfile) {
    return (
      <div className="rounded-lg border border-dashed border-stone-300 bg-surface p-8 text-center">
        <h1 className="text-xl font-semibold text-stone-900">Households</h1>
        <p className="mt-2 text-stone-600">
          To join or start a household, first answer the roommate questions. Households use them to see how well you
          fit every person already living there.
        </p>
        <Link href="/student/roommates/profile" className="mt-4 inline-block rounded-md bg-brand-700 px-4 py-2 font-medium text-white">
          Create my roommate profile
        </Link>
      </div>
    );
  }

  const pendingRequests = myRequests.filter((r) => r.status === "PENDING");
  const pastRequests = myRequests.filter((r) => r.status !== "PENDING").slice(0, 5);

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-stone-900">Households</h1>
          <p className="mt-1 text-stone-600">
            Already sharing with two or three people? Find someone who fits all of you, or join a group that has a spot.
          </p>
        </div>
        <Link href="/student/roommates" className="text-sm text-brand-700 underline underline-offset-4">Back to roommate matches</Link>
      </div>

      <p className="rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900">
        A household score compares you with every member, not just one. A dealbreaker with any one person rules the
        household out, and the weakest pair pulls the score down. Everyone in the household has to say yes before
        anyone new joins.
      </p>

      {notice && <FormMessage kind={notice.kind}>{notice.text}</FormMessage>}

      {invites.length > 0 && (
        <section aria-labelledby="invites-heading" className="space-y-3">
          <h2 id="invites-heading" className="text-lg font-semibold text-stone-900">Invitations for you</h2>
          <ul className="space-y-3">
            {invites.map((inv) => (
              <li key={inv.id} className="rounded-lg border border-brand-200 bg-brand-50/40 p-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="font-semibold text-stone-900">{inv.household.name}</div>
                    <HouseholdFacts h={inv.household} />
                    <p className="mt-1 text-sm text-stone-700">
                      {inv.invitedByName ?? "A member"} invited you · {formatDate(inv.createdAt)}
                    </p>
                    {inv.message && <p className="mt-1 text-sm text-stone-700">“{inv.message}”</p>}
                  </div>
                  {inv.fit?.percent != null && <ScoreBadge fit={inv.fit} />}
                </div>
                {inv.fit && <FitBreakdown fit={inv.fit} />}
                <div className="mt-3 flex gap-2 text-sm">
                  <button type="button" onClick={() => act(`${BASE}/invites/${inv.id}/accept`, `You joined ${inv.household.name}.`)}
                    className="rounded-md bg-brand-700 px-3 py-1.5 font-medium text-white">Accept and join</button>
                  <button type="button" onClick={() => act(`${BASE}/invites/${inv.id}/decline`, "Invitation declined.")}
                    className="rounded-md border border-stone-300 bg-surface px-3 py-1.5">Decline</button>
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      {mine === undefined ? (
        <p className="text-stone-600">Loading…</p>
      ) : mine ? (
        <MyHousehold h={mine} act={act} save={save} />
      ) : (
        <>
          <StartHousehold save={save} />

          {pendingRequests.length > 0 && (
            <section aria-labelledby="my-requests-heading" className="space-y-3">
              <h2 id="my-requests-heading" className="text-lg font-semibold text-stone-900">Your requests to join</h2>
              <ul className="space-y-2">
                {pendingRequests.map((r) => (
                  <li key={r.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-stone-200 bg-surface p-3 text-sm">
                    <span>
                      <span className="font-medium text-stone-900">{r.household.name}</span>
                      <span className="text-stone-600"> · {r.approvals} of {r.membersNeeded} members have said yes</span>
                    </span>
                    <button type="button" onClick={() => act(`${BASE}/my-requests/${r.id}/withdraw`, "Request withdrawn.")}
                      className="rounded-md border border-stone-300 px-3 py-1.5">Withdraw</button>
                  </li>
                ))}
              </ul>
            </section>
          )}

          <section aria-labelledby="browse-heading" className="space-y-3">
            <h2 id="browse-heading" className="text-lg font-semibold text-stone-900">
              Households looking for someone{matches ? ` (${matches.length})` : ""}
            </h2>
            {matches === null ? <p className="text-stone-600">Finding households…</p> : matches.length === 0 ? (
              <p className="rounded-lg border border-dashed border-stone-300 bg-surface p-6 text-center text-stone-600">
                No household with an open spot fits you right now. Only households where you have no dealbreaker with
                any member, and the rent fits your budget, are shown.
              </p>
            ) : (
              <ul className="space-y-4">
                {matches.map((m) => (
                  <MatchCard key={m.household.id} match={m}
                    onJoin={(text) => act(`${BASE}/${m.household.id}/join`, `Request sent to ${m.household.name}. Every member will be asked.`, { message: text })} />
                ))}
              </ul>
            )}
          </section>

          {pastRequests.length > 0 && (
            <section aria-labelledby="past-heading" className="space-y-2">
              <h2 id="past-heading" className="text-base font-semibold text-stone-900">Earlier requests</h2>
              <ul className="space-y-1 text-sm text-stone-700">
                {pastRequests.map((r) => (
                  <li key={r.id}>{r.household.name}: {STATUS_TEXT[r.status]}{r.decidedAt && ` · ${formatDate(r.decidedAt)}`}</li>
                ))}
              </ul>
            </section>
          )}
        </>
      )}
    </div>
  );
}

type Act = (path: string, success: string, body?: unknown, method?: "POST" | "PUT") => Promise<boolean>;
type Save = (method: "POST" | "PUT", body: unknown) => Promise<Record<string, string> | null>;

function HouseholdFacts({ h }: { h: { locality: string | null; rentPerPerson: number | null; openSpots: number; memberCount?: number } }) {
  const facts = [
    h.memberCount != null && `${h.memberCount} ${h.memberCount === 1 ? "person" : "people"} living together`,
    h.locality,
    h.rentPerPerson != null && `${formatRupees(h.rentPerPerson)}/month each`,
    `${h.openSpots} open ${h.openSpots === 1 ? "spot" : "spots"}`,
  ].filter(Boolean);
  return <div className="text-sm text-stone-600">{facts.join(" · ")}</div>;
}

function ScoreBadge({ fit }: { fit: GroupFit }) {
  return (
    <div className="text-right">
      <div className="text-2xl font-bold text-brand-800">{fit.percent}%</div>
      <div className="text-xs text-stone-500">group fit</div>
      <div className="text-xs text-stone-500">average {fit.averagePercent}% · weakest {fit.weakestPercent}%</div>
    </div>
  );
}

function scoreColour(percent: number | null) {
  if (percent == null) return "bg-red-600";
  if (percent >= 75) return "bg-brand-700";
  if (percent >= 50) return "bg-amber-500";
  return "bg-red-500";
}

/**
 * One row per member: their pair score with the student, and what to talk about. The texts are written from the
 * student's side, so when members look at an applicant we name the applicant instead of saying "you".
 */
function FitBreakdown({ fit, applicant }: { fit: GroupFit; applicant?: string }) {
  const toggle = applicant ? `What ${applicant} has in common with each of you` : "What each person has in common with you";
  const [open, setOpen] = useState(false);
  return (
    <div className="mt-3">
      {fit.dealbreakers.length > 0 && (
        <ul className="mb-2 list-disc pl-5 text-sm text-red-800">{fit.dealbreakers.map((d) => <li key={d}>{d}</li>)}</ul>
      )}
      {fit.notes.length > 0 && (
        <ul className="mb-2 space-y-1 text-sm text-amber-900">
          {fit.notes.map((n) => <li key={n} className="rounded-md bg-amber-50 px-2 py-1">Note{applicant ? ` about ${applicant}` : ""}: {n}</li>)}
        </ul>
      )}
      <ul className="space-y-2">
        {fit.members.map((m) => (
          <li key={m.person.userId} className="text-sm">
            <div className="flex items-center gap-3">
              <span className="w-40 shrink-0 font-medium text-stone-800">
                {m.person.shortName}
                {fit.weakestMember === m.person.shortName && fit.members.length > 1 && (
                  <span className="ml-1 text-xs font-normal text-amber-800">(weakest)</span>
                )}
              </span>
              <span className="h-2 flex-1 overflow-hidden rounded-full bg-stone-100" aria-hidden="true">
                <span className={`block h-full rounded-full ${scoreColour(m.result.percent)}`} style={{ width: `${m.result.percent ?? 100}%` }} />
              </span>
              <span className="w-24 shrink-0 text-right tabular-nums text-stone-700">
                {m.result.percent == null ? "Ruled out" : `${m.result.percent}%`}
              </span>
              {!applicant && (
                <Link href={`/student/roommates/simulate?with=${m.person.userId}`} className="w-28 shrink-0 text-right text-xs text-brand-700 underline underline-offset-4">
                  Simulate a week
                </Link>
              )}
            </div>
            {open && (
              <div className="ml-0 mt-1 grid gap-2 rounded-md bg-stone-50 p-2 sm:ml-43 sm:grid-cols-2">
                <div>
                  <div className="text-xs font-medium text-green-800">In common</div>
                  {m.result.matches.length === 0 ? <p className="text-stone-500">Nothing stated.</p> : (
                    <ul className="list-disc pl-5 text-stone-700">{m.result.matches.map((x) => <li key={x}>{x}</li>)}</ul>
                  )}
                </div>
                <div>
                  <div className="text-xs font-medium text-amber-800">Talk about</div>
                  {m.result.differences.length === 0 ? <p className="text-stone-500">No differences.</p> : (
                    <ul className="list-disc pl-5 text-stone-700">{m.result.differences.map((x) => <li key={x}>{x}</li>)}</ul>
                  )}
                </div>
              </div>
            )}
          </li>
        ))}
      </ul>
      <button type="button" onClick={() => setOpen(!open)} aria-expanded={open} className="mt-2 text-sm text-brand-700 underline underline-offset-4">
        {open ? "Hide" : toggle}
      </button>
      {open && applicant && <p className="mt-1 text-xs text-stone-500">Written from {applicant}&apos;s side: “you” means {applicant}.</p>}
    </div>
  );
}

function MatchCard({ match, onJoin }: { match: HouseholdMatch; onJoin: (message: string) => Promise<boolean> }) {
  const { household: h, fit } = match;
  const [writing, setWriting] = useState(false);
  const [text, setText] = useState("");
  const status = match.myRequestStatus;

  return (
    <li className="rounded-lg border border-stone-200 bg-surface p-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <div className="font-semibold text-stone-900">{h.name}</div>
          <HouseholdFacts h={h} />
          {h.about && <p className="mt-1 text-sm text-stone-700">{h.about}</p>}
        </div>
        <ScoreBadge fit={fit} />
      </div>
      <FitBreakdown fit={fit} />

      <div className="mt-4 flex flex-wrap items-center gap-2 border-t border-stone-100 pt-3 text-sm">
        {status === "PENDING" ? (
          <span className="text-stone-600">Request sent: waiting for every member to answer.</span>
        ) : status === "DECLINED" ? (
          <span className="text-stone-600">This household said no to your last request.</span>
        ) : !writing && (
          <button type="button" onClick={() => setWriting(true)} className="rounded-md bg-brand-700 px-3 py-1.5 font-medium text-white">
            Ask to join
          </button>
        )}
        <span className="ml-auto text-xs text-stone-500">Members&apos; full names and contacts are shared only after everyone agrees.</span>
      </div>
      {writing && (
        <form onSubmit={async (e) => { e.preventDefault(); if (await onJoin(text)) setWriting(false); }} className="mt-3 space-y-2">
          <label htmlFor={`join-${h.id}`} className="text-sm text-stone-700">
            A short note to the members (optional). Say when you would move in.
          </label>
          <textarea id={`join-${h.id}`} value={text} onChange={(e) => setText(e.target.value)} maxLength={500} rows={2}
            className="block w-full rounded-md border border-stone-300 px-3 py-2 text-sm" />
          <div className="flex gap-2">
            <button type="submit" className="rounded-md bg-brand-700 px-3 py-1.5 text-sm font-medium text-white">Send request</button>
            <button type="button" onClick={() => setWriting(false)} className="rounded-md border border-stone-300 px-3 py-1.5 text-sm">Cancel</button>
          </div>
        </form>
      )}
    </li>
  );
}

type FormState = { name: string; locality: string; rentPerPerson: string; openSpots: string; about: string };

function HouseholdForm({ initial, submitLabel, onSubmit, onCancel }: {
  initial: FormState;
  submitLabel: string;
  onSubmit: (body: unknown) => Promise<Record<string, string> | null>;
  onCancel?: () => void;
}) {
  const [f, setF] = useState(initial);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [pending, setPending] = useState(false);
  const set = (k: keyof FormState) => (v: string) => setF({ ...f, [k]: v });

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    const rent = f.rentPerPerson.replace(/[,\s₹]/g, "");
    if (rent && !/^\d+$/.test(rent)) {
      setErrors({ rentPerPerson: "Enter the rent as a number, for example 9000." });
      return;
    }
    setPending(true);
    const fieldErrors = await onSubmit({
      name: f.name,
      locality: f.locality,
      rentPerPerson: rent ? Number(rent) : null,
      openSpots: Number(f.openSpots),
      about: f.about,
    });
    setPending(false);
    setErrors(fieldErrors ?? {});
  }

  return (
    <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2">
      <TextField label="Household name" value={f.name} onChange={set("name")} error={errors.name} required maxLength={80}
        hint="Something your group will recognise, e.g. “Matunga 2BHK”." />
      <TextField label="Area" value={f.locality} onChange={set("locality")} error={errors.locality} maxLength={100}
        hint="Where you live or plan to live." />
      <TextField label="Rent per person (₹/month)" value={f.rentPerPerson} onChange={set("rentPerPerson")} inputMode="numeric"
        error={errors.rentPerPerson} hint="Leave empty if you have not found a place yet." />
      <SelectField label="Open spots" value={f.openSpots} onChange={set("openSpots")} error={errors.openSpots}
        options={[0, 1, 2, 3, 4, 5].map((n) => ({ value: String(n), label: n === 0 ? "None: not looking right now" : `${n}` }))}
        hint="Students can find your household and ask to join only while it has an open spot." />
      <div className="sm:col-span-2">
        <label htmlFor="household-about" className="block text-sm font-medium text-stone-800">About the household</label>
        <textarea id="household-about" value={f.about} onChange={(e) => set("about")(e.target.value)} maxLength={300} rows={2}
          className="mt-1 block w-full rounded-md border border-stone-300 px-3 py-2 text-sm"
          aria-invalid={errors.about ? true : undefined} />
        {errors.about && <p className="mt-1 text-sm text-red-700">{errors.about}</p>}
      </div>
      <div className="flex gap-2 sm:col-span-2">
        <button type="submit" disabled={pending} className="rounded-md bg-brand-700 px-4 py-2 font-medium text-white disabled:opacity-60">
          {pending ? "Saving…" : submitLabel}
        </button>
        {onCancel && <button type="button" onClick={onCancel} className="rounded-md border border-stone-300 px-4 py-2">Cancel</button>}
      </div>
    </form>
  );
}

function StartHousehold({ save }: { save: Save }) {
  const [open, setOpen] = useState(false);
  return (
    <section aria-labelledby="start-heading" className="rounded-lg border border-stone-200 bg-surface p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 id="start-heading" className="text-lg font-semibold text-stone-900">Living with others already?</h2>
          <p className="text-sm text-stone-600">
            Start a household, invite the people you live with from your roommate connections, and open a spot to find
            someone who fits all of you.
          </p>
        </div>
        {!open && (
          <button type="button" onClick={() => setOpen(true)} className="rounded-md bg-brand-700 px-4 py-2 font-medium text-white">
            Start a household
          </button>
        )}
      </div>
      {open && (
        <div className="mt-4">
          <HouseholdForm
            initial={{ name: "", locality: "", rentPerPerson: "", openSpots: "1", about: "" }}
            submitLabel="Create household"
            onCancel={() => setOpen(false)}
            onSubmit={async (body) => {
              const errors = await save("POST", body);
              if (!errors) setOpen(false);
              return errors;
            }}
          />
        </div>
      )}
    </section>
  );
}

function MyHousehold({ h, act, save }: { h: HouseholdView; act: Act; save: Save }) {
  const [editing, setEditing] = useState(false);
  const [inviteId, setInviteId] = useState("");
  const [inviteText, setInviteText] = useState("");
  const [confirmLeave, setConfirmLeave] = useState(false);

  return (
    <section aria-labelledby="mine-heading" className="space-y-5 rounded-lg border border-stone-200 bg-surface p-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-medium uppercase tracking-wide text-brand-700">Your household</p>
          <h2 id="mine-heading" className="text-xl font-semibold text-stone-900">{h.name}</h2>
          <HouseholdFacts h={{ ...h, memberCount: h.members.length }} />
          {h.about && <p className="mt-1 text-sm text-stone-700">{h.about}</p>}
        </div>
        <div className="flex flex-wrap gap-2 text-sm">
          {h.members.length >= 2 && (
            <Link href="/student/agreements" className="rounded-md border border-brand-700 px-3 py-1.5 font-medium text-brand-800 hover:bg-brand-50">
              House agreement
            </Link>
          )}
          {!editing && (
            <button type="button" onClick={() => setEditing(true)} className="rounded-md border border-stone-300 px-3 py-1.5">
              Edit details
            </button>
          )}
        </div>
      </div>

      {editing && (
        <HouseholdForm
          initial={{
            name: h.name,
            locality: h.locality ?? "",
            rentPerPerson: h.rentPerPerson == null ? "" : String(h.rentPerPerson),
            openSpots: String(h.openSpots),
            about: h.about ?? "",
          }}
          submitLabel="Save"
          onCancel={() => setEditing(false)}
          onSubmit={async (body) => {
            const errors = await save("PUT", body);
            if (!errors) setEditing(false);
            return errors;
          }}

        />
      )}

      <div>
        <h3 className="text-base font-semibold text-stone-900">Members ({h.members.length})</h3>
        <ul className="mt-2 grid gap-3 sm:grid-cols-2">
          {h.members.map((m) => (
            <li key={m.userId} className="rounded-md border border-stone-200 p-3 text-sm">
              <div className="font-medium text-stone-900">{m.displayName}{m.me && <span className="ml-1 text-xs text-stone-500">(you)</span>}</div>
              <div className="text-stone-600">{[m.course, m.yearOfStudy && `Year ${m.yearOfStudy}`, m.college].filter(Boolean).join(" · ")}</div>
              {!m.me && <div className="mt-1 text-stone-800">{m.email}{m.phone && ` · ${m.phone}`}</div>}
              <div className="text-xs text-stone-500">Joined {formatDate(m.joinedAt)}</div>
              {!m.me && (
                <Link href={`/student/roommates/simulate?with=${m.userId}`} className="mt-1 inline-block text-xs text-brand-700 underline underline-offset-4">
                  Simulate a week together
                </Link>
              )}
            </li>
          ))}
        </ul>
      </div>

      <div>
        <h3 className="text-base font-semibold text-stone-900">Requests to join ({h.joinRequests.length})</h3>
        {h.joinRequests.length === 0 ? (
          <p className="mt-1 text-sm text-stone-600">
            {h.openSpots > 0 ? "No requests yet. Students who fit everyone here can find your household." :
              "Your household has no open spot, so it is not shown to other students. Edit the details to open one."}
          </p>
        ) : (
          <ul className="mt-2 space-y-3">
            {h.joinRequests.map((r) => (
              <li key={r.id} className="rounded-md border border-stone-200 p-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="font-semibold text-stone-900">{r.applicant.shortName}</div>
                    <div className="text-sm text-stone-600">
                      {[r.applicant.course, r.applicant.yearOfStudy && `Year ${r.applicant.yearOfStudy}`, r.applicant.college].filter(Boolean).join(" · ")}
                    </div>
                    {r.applicant.about && <p className="mt-1 text-sm text-stone-700">{r.applicant.about}</p>}
                    {r.message && <p className="mt-1 text-sm text-stone-700">“{r.message}”</p>}
                    <p className="text-xs text-stone-500">Asked {formatDate(r.createdAt)}</p>
                    <Link href={`/student/roommates/simulate?with=${r.applicant.userId}`} className="text-sm text-brand-700 underline underline-offset-4">
                      Simulate a week with {r.applicant.shortName}
                    </Link>
                  </div>
                  {r.fit.percent != null ? <ScoreBadge fit={r.fit} /> : <span className="text-sm font-medium text-red-700">Not compatible now</span>}
                </div>
                <FitBreakdown fit={r.fit} applicant={r.applicant.shortName} />
                <div className="mt-3 text-sm">
                  <div className="text-stone-700">
                    Votes:{" "}
                    {r.votes.map((v, i) => (
                      <span key={v.memberId}>
                        {i > 0 && ", "}
                        {v.memberName}{" "}
                        <span className={v.approve == null ? "text-stone-500" : v.approve ? "text-green-800" : "text-red-700"}>
                          {v.approve == null ? "(not yet)" : v.approve ? "(yes)" : "(no)"}
                        </span>
                      </span>
                    ))}
                  </div>
                  <div className="mt-2 flex flex-wrap items-center gap-2">
                    <button type="button" onClick={() => act(`${BASE}/mine/requests/${r.id}/vote`, "Your yes is recorded. They join once everyone agrees.", { approve: true })}
                      className={`rounded-md px-3 py-1.5 font-medium ${r.myVote === true ? "border border-green-700 bg-green-50 text-green-800" : "bg-brand-700 text-white"}`}>
                      {r.myVote === true ? "You said yes" : "Yes, they can join"}
                    </button>
                    <button type="button" onClick={() => act(`${BASE}/mine/requests/${r.id}/vote`, "Request declined.", { approve: false })}
                      className="rounded-md border border-stone-300 px-3 py-1.5">No</button>
                    <span className="ml-auto"><ReportButton targetType="USER" targetId={r.applicant.userId} /></span>
                  </div>
                </div>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div>
        <h3 className="text-base font-semibold text-stone-900">Invite someone you live with</h3>
        <p className="text-sm text-stone-600">
          You can invite your roommate connections. To connect with someone first, use{" "}
          <Link href="/student/roommates" className="text-brand-700 underline underline-offset-4">roommate matches</Link>.
        </p>
        {h.invitable.length === 0 ? (
          <p className="mt-2 text-sm text-stone-500">No connections to invite (people already in a household are not listed).</p>
        ) : (
          <form className="mt-2 grid gap-3 sm:grid-cols-[16rem_1fr_auto] sm:items-end"
            onSubmit={async (e) => {
              e.preventDefault();
              if (await act(`${BASE}/mine/invites`, "Invitation sent.", { studentId: Number(inviteId), message: inviteText })) {
                setInviteId("");
                setInviteText("");
              }
            }}>
            <SelectField label="Connection" value={inviteId} onChange={setInviteId}
              options={[{ value: "", label: "Choose…" }, ...h.invitable.map((c) => ({ value: String(c.userId), label: c.displayName }))]} />
            <TextField label="Note (optional)" value={inviteText} onChange={setInviteText} maxLength={500} />
            <button type="submit" disabled={!inviteId} className="rounded-md bg-brand-700 px-4 py-2 font-medium text-white disabled:opacity-50">Invite</button>
          </form>
        )}
        {h.invites.length > 0 && (
          <ul className="mt-3 space-y-2 text-sm">
            {h.invites.map((i) => (
              <li key={i.id} className="flex flex-wrap items-center justify-between gap-2 rounded-md bg-stone-50 px-3 py-2">
                <span>{i.inviteeName} invited{i.invitedByName && ` by ${i.invitedByName}`} · {formatDate(i.createdAt)} · waiting</span>
                <button type="button" onClick={() => act(`${BASE}/invites/${i.id}/withdraw`, "Invitation withdrawn.")}
                  className="rounded-md border border-stone-300 bg-surface px-3 py-1">Withdraw</button>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="border-t border-stone-100 pt-4 text-sm">
        {!confirmLeave ? (
          <button type="button" onClick={() => setConfirmLeave(true)} className="text-red-700 underline underline-offset-4">Leave this household</button>
        ) : (
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-stone-800">
              {h.members.length === 1 ? "You are the only member, so the household will be deleted." : "The others stay in the household."} Leave?
            </span>
            <button type="button" onClick={() => act(`${BASE}/mine/leave`, "You left the household.")} className="rounded-md bg-red-700 px-3 py-1.5 font-medium text-white">Yes, leave</button>
            <button type="button" onClick={() => setConfirmLeave(false)} className="rounded-md border border-stone-300 px-3 py-1.5">Cancel</button>
          </div>
        )}
      </div>
    </section>
  );
}
