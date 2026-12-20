"use client";

import ConflictSimulator, { type Conflict } from "./ConflictSimulator";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { FormMessage, TextField } from "@/components/form";
import { api, errorMessage } from "@/lib/api";

type Signer = { name: string; me: boolean; signature: string | null; signedAt: string | null };
type Document = { conflicts: Conflict[]; rules: string[]; clauses: string; signers: Signer[]; locked: boolean };

export default function Agreement() {
  const { kind, id } = useParams<{ kind: string; id: string }>();
  if (!["pair", "group"].includes(kind) || !/^\d+$/.test(id)) return <p>Invalid agreement link.</p>;
  return <AgreementView key={kind + id} path={"/api/v1/student/roommates/agreements/" + kind + "/" + id} />;
}

function AgreementView({ path }: { path: string }) {
  const [doc, setDoc] = useState<Document | null>(null);
  const [signature, setSignature] = useState("");
  const [error, setError] = useState("");
  const [ruleError, setRuleError] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let active = true;
    api<Document>(path).then((d) => { if (active) setDoc(d); })
      .catch((e) => { if (active) setError(errorMessage(e)); });
    return () => { active = false; };
  }, [path]);

  const me = doc?.signers.find((s) => s.me);
  const count = doc?.signers.filter((s) => s.signedAt).length ?? 0;

  async function revise(key: string, include: boolean) {
    if (!doc || busy || count) return;
    setBusy(true);
    setRuleError("");
    setError("");
    try {
      setDoc(await api<Document>(path + "/rules", { method: "POST", json: { key, include, clauses: doc.clauses } }));
      setSignature("");
    } catch (e) {
      setRuleError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  async function sign() {
    if (!doc || busy) return;
    setRuleError("");
    setBusy(true);
    setError("");
    try {
      setDoc(await api<Document>(path, { method: "POST", json: { signature, clauses: doc.clauses } }));
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <article className="agreement space-y-5">
      <div className="flex items-center justify-between text-sm text-teal-800 print:hidden">
        <Link href="/student/roommates">← Roommates</Link>
        <button type="button" onClick={() => window.location.reload()}>Refresh</button>
      </div>
      <div className="rounded-3xl bg-teal-900 p-6 text-white print:bg-white print:p-0 print:text-black">
        <p className="text-xs font-semibold uppercase tracking-widest">CampusNest · Shared home</p>
        <h1 className="my-2 text-3xl font-semibold">Roommate agreement</h1>
        {doc && <p aria-live="polite">{doc.locked ? "Signed and locked" : count ? "Awaiting signatures" : "Draft"} · {count} of {doc.signers.length} signed</p>}
      </div>
      {!doc && !error && <p>Loading agreement…</p>}
      {doc && (
        <>
          <p className="text-sm text-slate-600 print:hidden">
            {count ? "The first signature fixed these terms. Further profile changes will not alter this copy."
              : "Compiled from everyone’s saved roommate preferences. Discuss these terms together and update your profiles before signing. The first signature freezes the text."}
          </p>
          <ConflictSimulator conflicts={doc.conflicts} rules={doc.rules} frozen={count > 0} busy={busy} onChange={revise} />
          {ruleError && <FormMessage kind="error">{ruleError}</FormMessage>}
          <ol className="divide-y divide-slate-100 rounded-2xl bg-white px-5 print:px-0">
            {doc.clauses.split("\n").map((line, i) => {
              const separator = line.indexOf("|");
              return (
                <li key={i} className="flex break-inside-avoid gap-4 py-4">
                  <span className="font-semibold text-teal-700">{String(i + 1).padStart(2, "0")}</span>
                  <div>
                    <h2 className="font-semibold">{line.slice(0, separator)}</h2>
                    <p className="mt-1 text-sm leading-6 text-slate-700">{line.slice(separator + 1)}</p>
                  </div>
                </li>
              );
            })}
          </ol>
          <section className="space-y-3 rounded-lg border border-slate-200 bg-white p-5">
            <h2 className="font-semibold">Signatures</h2>
            {doc.signers.map((s, i) => (
              <div key={i} className="flex break-inside-avoid flex-wrap items-center justify-between gap-1 border-t border-slate-100 pt-3">
                <span className={s.signature ? "font-serif text-xl italic" : "text-sm"}>{s.signature ?? s.name}{s.me && " (you)"}</span>
                <span className="text-xs text-slate-600">{s.signedAt ? "Signed " + new Date(s.signedAt).toLocaleString("en-IN", { dateStyle: "medium", timeStyle: "long" }) : "Pending"}</span>
              </div>
            ))}
          </section>
          {me && !me.signature && !doc.locked && (
            <form key={doc.clauses} className="space-y-3 rounded-2xl bg-teal-50 p-5 print:hidden" onSubmit={(e) => { e.preventDefault(); sign(); }}>
              <TextField label={"Type your name exactly as shown — " + me.name} value={signature} onChange={setSignature} maxLength={60} required />
              <label className="flex items-center gap-2 text-sm">
                <input type="checkbox" required /> I have reviewed and agree to these terms. My signature is permanent.
              </label>
              <button disabled={busy || signature.trim() !== me.name} className="rounded-xl bg-teal-700 px-5 font-semibold text-white disabled:opacity-50">
                {busy ? "Signing…" : "Sign agreement"}
              </button>
            </form>
          )}
          <button onClick={() => window.print()} className="w-full rounded-xl border border-teal-700 font-semibold text-teal-800 print:hidden">Print / Save as PDF</button>
        </>
      )}
      {error && <FormMessage kind="error">{error}</FormMessage>}
    </article>
  );
}
