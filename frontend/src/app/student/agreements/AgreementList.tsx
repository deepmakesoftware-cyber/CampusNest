"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { FormMessage } from "@/components/form";
import { api, errorMessage } from "@/lib/api";
import { formatDate } from "@/lib/listingLabels";
import type { Agreement, AgreementSummary, ConnectionView, HouseholdView } from "@/lib/types";

const BASE = "/api/v1/student/agreements";

export default function AgreementList() {
  const router = useRouter();
  const [agreements, setAgreements] = useState<AgreementSummary[] | null>(null);
  const [connections, setConnections] = useState<ConnectionView[]>([]);
  const [household, setHousehold] = useState<HouseholdView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api<AgreementSummary[]>(BASE).then(setAgreements).catch((e) => setError(errorMessage(e)));
    api<ConnectionView[]>("/api/v1/student/roommates/connections").then(setConnections).catch(() => setConnections([]));
    api<HouseholdView | undefined>("/api/v1/student/households/mine").then((h) => setHousehold(h ?? null)).catch(() => setHousehold(null));
  }, []);

  async function start(body: { withUserId?: number; householdId?: number }) {
    setBusy(true);
    setError(null);
    try {
      const a = await api<Agreement>(BASE, { method: "POST", json: body });
      router.push(`/student/agreements/${a.id}`);
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold text-stone-900">Roommate agreements</h1>
        <p className="mt-1 text-stone-600">
          House rules written from everyone&apos;s roommate profile. Where you agree, the rule says so; where you differ,
          it proposes a middle way and marks it for discussion. Edit it together until everyone is happy.
        </p>
      </div>

      {error && <FormMessage kind="error">{error}</FormMessage>}

      <section aria-labelledby="mine-heading" className="space-y-3">
        <h2 id="mine-heading" className="text-lg font-semibold text-stone-900">Your agreements</h2>
        {agreements === null ? <p className="text-stone-600">Loading…</p> : agreements.length === 0 ? (
          <p className="rounded-lg border border-dashed border-stone-300 bg-surface p-6 text-center text-stone-600">
            No agreements yet. Start one below with a roommate connection or your household.
          </p>
        ) : (
          <ul className="space-y-3">
            {agreements.map((a) => (
              <li key={a.id}>
                <Link href={`/student/agreements/${a.id}`} className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-stone-200 bg-surface p-4 hover:border-brand-600">
                  <span>
                    <span className="block font-semibold text-stone-900">{a.title}</span>
                    <span className="text-sm text-stone-600">{a.partyNames.join(", ")} · changed {formatDate(a.updatedAt)}</span>
                  </span>
                  <span className="flex flex-wrap gap-2">
                    <span className={`rounded-full px-3 py-1 text-sm font-medium ${a.toDiscuss ? "bg-amber-50 text-amber-900" : "bg-green-50 text-green-800"}`}>
                      {a.toDiscuss ? `${a.toDiscuss} to discuss` : "All agreed"}
                    </span>
                    <span className={`rounded-full px-3 py-1 text-sm font-medium ${a.status === "SIGNED" ? "bg-green-50 text-green-800" : a.status === "SIGNING" ? "bg-amber-50 text-amber-900" : "bg-stone-100 text-stone-700"}`}>
                      {a.status === "SIGNED" ? "Signed" : a.status === "SIGNING" ? "Being signed" : "Not signed"}
                    </span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section aria-labelledby="start-heading" className="space-y-3 rounded-lg border border-stone-200 bg-surface p-5">
        <h2 id="start-heading" className="text-lg font-semibold text-stone-900">Start an agreement</h2>
        {household && household.members.length >= 2 && (
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-md bg-stone-50 p-3">
            <span className="text-sm text-stone-800">
              <span className="font-medium">{household.name}</span> · {household.members.map((m) => m.displayName).join(", ")}
            </span>
            <button type="button" disabled={busy} onClick={() => start({ householdId: household.id })}
              className="rounded-md bg-brand-700 px-3 py-1.5 text-sm font-medium text-white disabled:opacity-60">
              House agreement
            </button>
          </div>
        )}
        {connections.length === 0 ? (
          <p className="text-sm text-stone-600">
            Agreements are for people you have connected with. Find someone in{" "}
            <Link href="/student/roommates" className="text-brand-700 underline underline-offset-4">roommate matches</Link>.
          </p>
        ) : (
          <ul className="divide-y divide-stone-100">
            {connections.map((c) => (
              <li key={c.userId} className="flex flex-wrap items-center justify-between gap-3 py-2">
                <span className="text-sm text-stone-800">
                  <span className="font-medium">{c.displayName}</span>
                  <span className="text-stone-500"> · {[c.course, c.college].filter(Boolean).join(" · ")}</span>
                </span>
                <button type="button" disabled={busy} onClick={() => start({ withUserId: c.userId })}
                  className="rounded-md border border-brand-700 px-3 py-1.5 text-sm font-medium text-brand-800 hover:bg-brand-50 disabled:opacity-60">
                  Agreement with {c.displayName.split(" ")[0]}
                </button>
              </li>
            ))}
          </ul>
        )}
        <p className="text-xs text-stone-500">If one already exists for the same people, it opens instead of starting a new one.</p>
      </section>
    </div>
  );
}
