"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { FormMessage, TextField } from "@/components/form";
import { api, errorMessage } from "@/lib/api";
import { messageWarning } from "@/lib/profanityFilter";
import type { ConnectionView } from "@/lib/types";

type Application = {
  id: number; name: string; score: number; approvals: number; approved: boolean; mine: boolean;
};
type Group = {
  id: number; name: string; role: "INVITED" | "MEMBER" | "VISITOR" | "MATCHED";
  confirmed: number; members: string[]; preferences: string; score: number | null;
  matched: boolean; applications: Application[];
};

const url = "/api/v1/student/roommates/groups";
const primary = "inline-flex min-h-11 items-center rounded-xl bg-teal-700 px-4 text-sm font-medium text-white disabled:opacity-50";
const secondary = "rounded-xl border border-slate-300 px-4 text-sm text-slate-700";

export default function Groups({ connections }: { connections: ConnectionView[] }) {
  const [groups, setGroups] = useState<Group[] | null>(null);
  const [name, setName] = useState("");
  const [members, setMembers] = useState<number[]>([]);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let active = true;
    api<Group[]>(url).then((data) => { if (active) setGroups(data); })
      .catch((e) => { if (active) setError(errorMessage(e)); });
    return () => { active = false; };
  }, []);

  async function run(path?: string, create = false) {
    setBusy(true);
    setError("");
    try {
      if (create) {
        const warning = await messageWarning(name);
        if (warning) return setError(warning);
        await api(url, { method: "POST", json: { name, members } });
        setName("");
        setMembers([]);
      } else if (path) {
        await api(url + path, { method: "POST" });
      }
      setGroups(await api<Group[]>(url));
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between gap-2">
        <h2 className="text-lg font-semibold">Roommate groups</h2>
        <button className={secondary} disabled={busy} onClick={() => run()}>Refresh</button>
      </div>
      <details className="rounded-2xl bg-teal-900 p-4 text-white">
        <summary className="cursor-pointer py-2 font-semibold">Create a group · Find one more roommate</summary>
        <p className="my-3 text-sm text-teal-50">
          Invite accepted connections with visible profiles. Everyone confirms before the group appears in discovery.
          All members must approve a new roommate. Matched roommates can see each other’s names and sign together.
        </p>
        {!connections.length ? <p>Connect with a roommate first to send invitations.</p> : (
          <form className="space-y-3 rounded-xl bg-white p-4 text-slate-900" onSubmit={(e) => { e.preventDefault(); run(undefined, true); }}>
            <TextField label="Group name" placeholder="e.g. Matunga study flat" required maxLength={60} value={name} onChange={setName}
              hint="Use a general name. Leave out contact details and your exact address." />
            <fieldset>
              <legend className="text-sm font-medium">Invite roommates</legend>
              {connections.map((c) => (
                <label key={c.userId} className="flex min-h-11 items-center gap-3 text-sm">
                  <input type="checkbox" checked={members.includes(c.userId)}
                    disabled={members.length >= 10 && !members.includes(c.userId)}
                    onChange={(e) => setMembers(e.target.checked ? [...members, c.userId] : members.filter((id) => id !== c.userId))} />
                  {c.displayName}
                </label>
              ))}
            </fieldset>
            <button className={primary} disabled={busy || !members.length || !name.trim()}>Send invitations</button>
          </form>
        )}
      </details>
      {error && <FormMessage kind="error">{error}</FormMessage>}
      {!groups && !error && <p>Loading groups…</p>}
      {groups?.length === 0 && <p className="rounded-xl bg-white p-5 text-slate-600">No groups available yet. Create one or check again later.</p>}
      {groups && [...groups].sort((a, b) => (b.score ?? 101) - (a.score ?? 101)).map((g) => {
        const visitor = g.role === "VISITOR";
        const waiting = g.confirmed < g.members.length && !g.matched;
        const act = (action: string, id?: number) => run("/" + g.id + "/" + action + (id ? "?application=" + id : ""));
        return (
          <section key={g.id} className="space-y-3 rounded-lg border border-slate-200 bg-white p-5">
            <div className="flex items-start justify-between gap-2">
              <div>
                <p className="text-xs font-semibold uppercase tracking-wide text-teal-700">
                  {g.matched ? "Matched" : waiting ? g.confirmed + " confirmed" : "One spot open"} · {g.members.length} roommates
                </p>
                <h3 className="text-lg font-semibold">{g.name}</h3>
                <p className="text-sm text-slate-600">{g.members.join(" · ")}</p>
              </div>
              {visitor && <div className="text-right text-teal-800"><strong className="text-2xl">{g.score}%</strong><p className="text-xs">average fit</p></div>}
            </div>
            <p className="rounded-xl bg-slate-50 p-3 text-sm">{g.preferences}</p>
            {g.role === "INVITED" && <p className="text-sm text-slate-600">Confirm to share your short name and combined habits with compatible students. A final match shares your full name in the agreement.</p>}
            {g.matched ? (
              <Link className={primary} href={"/student/roommates/agreement/group/" + g.id}>Agreement & conflict simulator →</Link>
            ) : visitor ? (
              <div className="space-y-2">
                <p className="text-xs text-slate-600">Average compatibility with all members. When everyone accepts, the group can see your full name in the agreement.</p>
                {!g.applications.length && <button disabled={busy} className={primary} onClick={() => act("apply")}>Request to join group</button>}
              </div>
            ) : (
              <div className="flex flex-wrap gap-2">
                {g.role === "INVITED" && <button disabled={busy} className={primary} onClick={() => act("confirm")}>Accept invitation</button>}
                <button disabled={busy} className={secondary} onClick={() => {
                  if (window.confirm("Cancel this group for all members and close its requests?")) act("close");
                }}>{g.role === "INVITED" ? "Decline" : "Cancel group"}</button>
              </div>
            )}
            {g.applications.map((a) => (
              <div key={a.id} className="space-y-2 border-t border-slate-200 pt-3 text-sm">
                <strong>{a.mine ? "Your request" : a.name + " wants to join · " + a.score + "% fit"}</strong>
                <p>{a.approvals} of {g.members.length} approved</p>
                <div className="flex flex-wrap items-center gap-2">
                  {!a.mine && (a.approved ? <span className="text-teal-800">You approved</span> :
                    <button className={primary} disabled={busy} onClick={() => act("accept", a.id)}>Approve</button>)}
                  <button className={secondary} disabled={busy} onClick={() => act(a.mine ? "withdraw" : "decline", a.id)}>
                    {a.mine ? "Withdraw" : "Decline"}
                  </button>
                </div>
              </div>
            ))}
          </section>
        );
      })}
    </div>
  );
}
