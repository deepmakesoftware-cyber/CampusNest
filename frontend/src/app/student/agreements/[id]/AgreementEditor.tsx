"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { MessageSquareWarning, Printer, RefreshCw } from "lucide-react";
import { useCallback, useEffect, useState } from "react";
import { FormMessage, TextField } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";
import { formatDate, formatDateTime } from "@/lib/listingLabels";
import type { Agreement, AgreementClause } from "@/lib/types";
import SignPanel from "./SignPanel";

const BASE = "/api/v1/student/agreements";

type Notice = { kind: "error" | "success"; text: string } | null;

export default function AgreementEditor() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const [agreement, setAgreement] = useState<Agreement | null>(null);
  const [notFound, setNotFound] = useState(false);
  const [notice, setNotice] = useState<Notice>(null);
  const [onlyDiscuss, setOnlyDiscuss] = useState(false);
  const [confirm, setConfirm] = useState<"rebuild" | "delete" | null>(null);

  const load = useCallback(() => {
    api<Agreement>(`${BASE}/${encodeURIComponent(id)}`).then(setAgreement).catch((e) => {
      if (e instanceof ApiError && e.status === 404) setNotFound(true);
      else setNotice({ kind: "error", text: errorMessage(e) });
    });
  }, [id]);

  useEffect(load, [load]);

  /** Sends a change. If someone else changed the agreement meanwhile, shows their version instead. */
  async function change(path: string, method: "POST" | "PUT" | "DELETE", body: unknown, success: string): Promise<boolean> {
    setNotice(null);
    try {
      const next = await api<Agreement | undefined>(path, { method, json: body });
      if (next) setAgreement(next);
      setNotice({ kind: "success", text: success });
      return true;
    } catch (e) {
      if (e instanceof ApiError && e.code === "STALE_REVISION") load();
      setNotice({ kind: "error", text: errorMessage(e) });
      return false;
    }
  }

  if (notFound) {
    return (
      <div className="rounded-lg border border-dashed border-stone-300 bg-surface p-8 text-center">
        <h1 className="text-xl font-semibold text-stone-900">Agreement not found</h1>
        <p className="mt-2 text-stone-600">It may have been deleted, or you are not one of its people.</p>
        <Link href="/student/agreements" className="mt-4 inline-block rounded-md bg-brand-700 px-4 py-2 font-medium text-white">My agreements</Link>
      </div>
    );
  }
  if (!agreement) return <p className="text-stone-600">Loading…</p>;

  const a = agreement;
  const clauses = onlyDiscuss ? a.clauses.filter((c) => c.needsDiscussion) : a.clauses;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3 print:hidden">
        <Link href="/student/agreements" className="text-sm text-brand-700 underline underline-offset-4">All agreements</Link>
        <div className="flex flex-wrap gap-2 text-sm">
          <button type="button" onClick={() => window.print()} className="inline-flex items-center gap-1.5 rounded-md border border-stone-300 bg-surface px-3 py-1.5">
            <Printer className="size-4" aria-hidden="true" /> Print or save as PDF
          </button>
          <button type="button" onClick={() => setConfirm("rebuild")} className="inline-flex items-center gap-1.5 rounded-md border border-stone-300 bg-surface px-3 py-1.5">
            <RefreshCw className="size-4" aria-hidden="true" /> Rebuild from profiles
          </button>
        </div>
      </div>

      {confirm === "rebuild" && (
        <ConfirmBar
          text="Write the generated clauses again from everyone's current roommate profile? Edits to them are replaced; clauses you added yourselves stay."
          action="Rebuild"
          onCancel={() => setConfirm(null)}
          onConfirm={async () => {
            if (await change(`${BASE}/${a.id}/rebuild`, "POST", { revision: a.revision }, "Rebuilt from everyone's current profile.")) setConfirm(null);
          }}
        />
      )}

      <header className="rounded-lg border border-stone-200 bg-surface p-5 print:border-0 print:p-0">
        <TitleEditor agreement={a} onSave={(title) => change(`${BASE}/${a.id}/title`, "PUT", { revision: a.revision, title }, "Title saved.")} />
        <p className="mt-1 text-stone-700">
          Between {a.parties.map((p) => p.displayName).join(", ")}
          {a.household && <> · household <Link href="/student/roommates/households" className="text-brand-700 underline underline-offset-4 print:no-underline">{a.household.name}</Link></>}
        </p>
        <p className="mt-1 text-xs text-stone-500">
          Version {a.revision} · last changed {formatDateTime(a.updatedAt)}{a.updatedByName && ` by ${a.updatedByName}`} · started {formatDate(a.createdAt)}
        </p>
        {a.membersChanged && (
          <p className="mt-3 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900 print:hidden">
            The household&apos;s members have changed since this was written. Rebuild it so it covers everyone living there now.
          </p>
        )}
      </header>

      {notice && <div className="print:hidden"><FormMessage kind={notice.kind}>{notice.text}</FormMessage></div>}

      {a.signatures.length > 0 && (
        <p className="rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900 print:hidden">
          {a.signatures.length} {a.signatures.length === 1 ? "person has" : "people have"} signed this version. Any change
          below, even marking a clause to discuss, clears every signature.
        </p>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3 print:hidden">
        <p className={`inline-flex items-center gap-2 rounded-full px-3 py-1 text-sm font-medium ${a.toDiscuss ? "bg-amber-50 text-amber-900" : "bg-green-50 text-green-800"}`}>
          <MessageSquareWarning className="size-4" aria-hidden="true" />
          {a.toDiscuss ? `${a.toDiscuss} of ${a.clauses.length} clauses to discuss` : "Every clause is agreed"}
        </p>
        <label className="flex items-center gap-2 text-sm text-stone-700">
          <input type="checkbox" checked={onlyDiscuss} onChange={(e) => setOnlyDiscuss(e.target.checked)} className="size-4 accent-brand-700" />
          Only show clauses to discuss
        </label>
      </div>

      <ol className="space-y-3">
        {clauses.map((c) => (
          <ClauseCard key={c.id} clause={c}
            onSave={(title, text, needsDiscussion) =>
              change(`${BASE}/${a.id}/clauses/${c.id}`, "PUT", { revision: a.revision, title, text, needsDiscussion }, "Clause saved.")}
            onRemove={() => change(`${BASE}/${a.id}/clauses/${c.id}?revision=${a.revision}`, "DELETE", undefined, "Clause removed.")}
          />
        ))}
      </ol>

      <AddClause onAdd={(title, text) => change(`${BASE}/${a.id}/clauses`, "POST", { revision: a.revision, title, text }, "Clause added. It is marked to discuss until everyone agrees.")} />

      <SignPanel agreement={a}
        onWithdraw={() => change(`${BASE}/${a.id}/withdraw-signature`, "POST", undefined, "Your signature is withdrawn.")}
        onSign={async (typedName, textHash) => {
          setNotice(null);
          try {
            setAgreement(await api<Agreement>(`${BASE}/${a.id}/sign`, { method: "POST", json: { revision: a.revision, typedName, consent: true, textHash } }));
            setNotice({ kind: "success", text: `Signed version ${a.revision}.` });
            return { ok: true };
          } catch (e) {
            if (e instanceof ApiError && (e.code === "STALE_REVISION" || e.code === "TEXT_CHANGED")) load();
            if (e instanceof ApiError && e.code === "NAME_MISMATCH") return { ok: false, nameError: e.fields.typedName ?? e.message };
            setNotice({ kind: "error", text: errorMessage(e) });
            return { ok: false };
          }
        }} />

      <div className="border-t border-stone-200 pt-4 text-sm print:hidden">
        {confirm === "delete" ? (
          <ConfirmBar text="Delete this agreement for everyone? This cannot be undone." action="Delete" danger
            onCancel={() => setConfirm(null)}
            onConfirm={async () => {
              try {
                await api(`${BASE}/${a.id}?revision=${a.revision}`, { method: "DELETE" });
                router.push("/student/agreements");
              } catch (e) {
                if (e instanceof ApiError && e.code === "STALE_REVISION") load();
                setNotice({ kind: "error", text: errorMessage(e) });
                setConfirm(null);
              }
            }} />
        ) : (
          <button type="button" onClick={() => setConfirm("delete")} className="text-red-700 underline underline-offset-4">Delete this agreement</button>
        )}
      </div>

      <p className="text-xs text-stone-500">
        This agreement is between the people named above, to help you live together. It does not replace your rental
        agreement with the owner.
      </p>
    </div>
  );
}

function ConfirmBar({ text, action, danger, onConfirm, onCancel }: {
  text: string;
  action: string;
  danger?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}) {
  return (
    <div className={`flex flex-wrap items-center gap-3 rounded-md border px-3 py-2 text-sm print:hidden ${danger ? "border-red-200 bg-red-50" : "border-amber-200 bg-amber-50"}`} role="alert">
      <span className="flex-1 text-stone-800">{text}</span>
      <button type="button" onClick={onConfirm} className={`rounded-md px-3 py-1.5 font-medium text-white ${danger ? "bg-red-700" : "bg-brand-700"}`}>{action}</button>
      <button type="button" onClick={onCancel} className="rounded-md border border-stone-300 bg-surface px-3 py-1.5">Cancel</button>
    </div>
  );
}

function TitleEditor({ agreement, onSave }: { agreement: Agreement; onSave: (title: string) => Promise<boolean> }) {
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(agreement.title);
  if (!editing) {
    return (
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="text-2xl font-semibold text-stone-900">{agreement.title}</h1>
        <button type="button" onClick={() => { setTitle(agreement.title); setEditing(true); }} className="text-sm text-brand-700 underline underline-offset-4 print:hidden">Rename</button>
      </div>
    );
  }
  return (
    <form className="flex flex-wrap items-end gap-2" onSubmit={async (e) => { e.preventDefault(); if (await onSave(title)) setEditing(false); }}>
      <div className="min-w-72 flex-1"><TextField label="Title" value={title} onChange={setTitle} maxLength={100} required /></div>
      <button type="submit" className="rounded-md bg-brand-700 px-3 py-2 font-medium text-white">Save</button>
      <button type="button" onClick={() => setEditing(false)} className="rounded-md border border-stone-300 px-3 py-2">Cancel</button>
    </form>
  );
}

function ClauseCard({ clause: c, onSave, onRemove }: {
  clause: AgreementClause;
  onSave: (title: string, text: string, needsDiscussion: boolean) => Promise<boolean>;
  onRemove: () => Promise<boolean>;
}) {
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(c.title);
  const [text, setText] = useState(c.text);

  return (
    <li className={`rounded-lg border bg-surface p-4 print:break-inside-avoid print:border-0 print:p-0 ${c.needsDiscussion ? "border-amber-300" : "border-stone-200"}`}>
      {editing ? (
        <form className="space-y-2" onSubmit={async (e) => { e.preventDefault(); if (await onSave(title, text, c.needsDiscussion)) setEditing(false); }}>
          <TextField label="Heading" value={title} onChange={setTitle} maxLength={80} required />
          <div>
            <label htmlFor={`clause-${c.id}`} className="block text-sm font-medium text-stone-800">Rule</label>
            <textarea id={`clause-${c.id}`} value={text} onChange={(e) => setText(e.target.value)} maxLength={600} rows={4} required
              className="mt-1 block w-full rounded-md border border-stone-300 px-3 py-2 text-sm" />
            <p className="mt-1 text-xs text-stone-500">{text.length}/600</p>
          </div>
          <div className="flex gap-2 text-sm">
            <button type="submit" className="rounded-md bg-brand-700 px-3 py-1.5 font-medium text-white">Save</button>
            <button type="button" onClick={() => { setTitle(c.title); setText(c.text); setEditing(false); }} className="rounded-md border border-stone-300 px-3 py-1.5">Cancel</button>
          </div>
        </form>
      ) : (
        <>
          <div className="flex flex-wrap items-start justify-between gap-2">
            <h2 className="font-semibold text-stone-900">{c.position}. {c.title}</h2>
            <span className={`rounded-full px-2.5 py-0.5 text-xs font-medium print:hidden ${c.needsDiscussion ? "bg-amber-100 text-amber-900" : "bg-green-50 text-green-800"}`}>
              {c.needsDiscussion ? "To discuss" : "Agreed"}
            </span>
          </div>
          <p className="mt-1 whitespace-pre-line text-stone-800">{c.text}</p>
          {c.basis && <p className="mt-2 text-xs text-stone-500 print:hidden">Based on: {c.basis}{c.edited && " (edited since)"}</p>}
          {!c.basis && c.category === "CUSTOM" && <p className="mt-2 text-xs text-stone-500 print:hidden">Added by you.</p>}
          <div className="mt-3 flex flex-wrap gap-2 text-sm print:hidden">
            <button type="button" onClick={() => onSave(c.title, c.text, !c.needsDiscussion)}
              className={c.needsDiscussion ? "rounded-md bg-brand-700 px-3 py-1.5 font-medium text-white" : "rounded-md border border-stone-300 px-3 py-1.5"}>
              {c.needsDiscussion ? "We agree on this" : "Needs discussion"}
            </button>
            <button type="button" onClick={() => { setTitle(c.title); setText(c.text); setEditing(true); }} className="rounded-md border border-stone-300 px-3 py-1.5">Edit</button>
            <button type="button" onClick={onRemove} className="px-2 py-1.5 text-stone-500 underline underline-offset-4">Remove</button>
          </div>
        </>
      )}
    </li>
  );
}

function AddClause({ onAdd }: { onAdd: (title: string, text: string) => Promise<boolean> }) {
  const [open, setOpen] = useState(false);
  const [title, setTitle] = useState("");
  const [text, setText] = useState("");
  if (!open) {
    return (
      <button type="button" onClick={() => setOpen(true)} className="rounded-md border border-dashed border-stone-400 px-4 py-2 text-sm text-stone-700 print:hidden">
        + Add your own clause
      </button>
    );
  }
  return (
    <form className="space-y-2 rounded-lg border border-stone-200 bg-surface p-4 print:hidden"
      onSubmit={async (e) => {
        e.preventDefault();
        if (await onAdd(title, text)) {
          setTitle("");
          setText("");
          setOpen(false);
        }
      }}>
      <TextField label="Heading" value={title} onChange={setTitle} maxLength={80} required placeholder="e.g. Plants, Pets, Wi-Fi" />
      <div>
        <label htmlFor="new-clause" className="block text-sm font-medium text-stone-800">Rule</label>
        <textarea id="new-clause" value={text} onChange={(e) => setText(e.target.value)} maxLength={600} rows={3} required
          className="mt-1 block w-full rounded-md border border-stone-300 px-3 py-2 text-sm" />
      </div>
      <div className="flex gap-2 text-sm">
        <button type="submit" className="rounded-md bg-brand-700 px-3 py-1.5 font-medium text-white">Add clause</button>
        <button type="button" onClick={() => setOpen(false)} className="rounded-md border border-stone-300 px-3 py-1.5">Cancel</button>
      </div>
    </form>
  );
}
