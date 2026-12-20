"use client";

import { CircleCheck, FileSignature, ShieldCheck, TriangleAlert } from "lucide-react";
import { useEffect, useState } from "react";
import { TextField } from "@/components/form";
import { useAuth } from "@/lib/auth";
import { formatDateTime } from "@/lib/listingLabels";
import type { Agreement } from "@/lib/types";

/** SHA-256 (hex) computed in the browser, to check the text on screen is the text the server will record. */
async function sha256(text: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, "0")).join("");
}

const STATUS = {
  DRAFT: { label: "Not signed yet", className: "border-stone-200 bg-stone-50 text-stone-800" },
  SIGNING: { label: "Being signed", className: "border-amber-300 bg-amber-50 text-amber-900" },
  SIGNED: { label: "Signed by everyone", className: "border-green-300 bg-green-50 text-green-800" },
} as const;

/** B19: typed name + consent + the fingerprint of the exact text. */
export default function SignPanel({ agreement: a, onSign, onWithdraw }: {
  agreement: Agreement;
  onSign: (typedName: string, textHash: string) => Promise<{ ok: boolean; nameError?: string }>;
  onWithdraw: () => Promise<boolean>;
}) {
  const { state } = useAuth();
  const me = state.status === "authenticated" ? state.user : null;
  const [localHash, setLocalHash] = useState<{ text: string; hash: string } | null>(null);
  const [typedName, setTypedName] = useState("");
  const [consent, setConsent] = useState(false);
  const [nameError, setNameError] = useState<string | undefined>();
  const [pending, setPending] = useState(false);

  useEffect(() => {
    let cancelled = false;
    sha256(a.canonicalText).then((hash) => !cancelled && setLocalHash({ text: a.canonicalText, hash }));
    return () => {
      cancelled = true;
    };
  }, [a.canonicalText]);

  const checked = localHash !== null && localHash.text === a.canonicalText;
  const matches = checked && localHash.hash === a.textHash;
  const s = STATUS[a.status];
  const waitingFor = a.parties.filter((p) => !p.signed).map((p) => p.displayName);

  return (
    <section aria-labelledby="sign-heading" className="space-y-4 rounded-lg border border-stone-200 bg-surface p-5 print:break-inside-avoid print:border-stone-400">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 id="sign-heading" className="flex items-center gap-2 text-lg font-semibold text-stone-900">
          <FileSignature className="size-5 text-brand-700" aria-hidden="true" /> Signatures
        </h2>
        <span className={`rounded-full border px-3 py-1 text-sm font-medium ${s.className}`}>{s.label}</span>
      </div>

      {a.signatures.length === 0 ? (
        <p className="text-sm text-stone-600">Nobody has signed version {a.revision} yet.</p>
      ) : (
        <ul className="space-y-2 text-sm">
          {a.signatures.map((sig) => (
            <li key={sig.userId} className="flex flex-wrap items-baseline justify-between gap-2 rounded-md bg-green-50 px-3 py-2">
              <span className="flex items-center gap-2 text-stone-900">
                <CircleCheck className="size-4 text-green-700" aria-hidden="true" />
                <span><span className="font-medium">{sig.displayName}</span> typed “{sig.typedName}”</span>
              </span>
              <span className="text-xs text-stone-600">
                {formatDateTime(sig.signedAt)} · version {sig.revision} · fingerprint {sig.textHash.slice(0, 12)}…
              </span>
            </li>
          ))}
        </ul>
      )}
      {a.status !== "SIGNED" && waitingFor.length > 0 && a.signatures.length > 0 && (
        <p className="text-sm text-stone-700">Waiting for {waitingFor.join(", ")}.</p>
      )}
      {a.status === "DRAFT" && a.signaturesClearedAt && (
        <p className="text-sm text-amber-900 print:hidden">
          Earlier signatures were cleared on {formatDateTime(a.signaturesClearedAt)}
          {a.signaturesClearedByName && ` when ${a.signaturesClearedByName} changed the agreement`}. Everyone signs again.
        </p>
      )}

      <div className="rounded-md bg-stone-50 p-3 text-xs text-stone-700">
        <div className="flex flex-wrap items-center gap-2">
          <ShieldCheck className="size-4 text-brand-700" aria-hidden="true" />
          <span className="font-medium">Fingerprint of version {a.revision} (SHA-256):</span>
        </div>
        <code className="mt-1 block break-all font-mono text-xs text-stone-800">{a.textHash}</code>
        <p className="mt-1 print:hidden">
          {!checked ? "Checking in your browser…" : matches
            ? "Checked in your browser: it matches the text on this page."
            : "Warning: the text on this page does not match the fingerprint. Reload before signing."}
        </p>
        <details className="mt-2 print:hidden">
          <summary className="cursor-pointer text-brand-800">Show the exact text that is signed</summary>
          <pre className="mt-2 max-h-80 overflow-auto whitespace-pre-wrap rounded border border-stone-200 bg-surface p-2 font-mono text-xs">{a.canonicalText}</pre>
        </details>
      </div>

      <div className="print:hidden">
        {a.signedByMe ? (
          <div className="flex flex-wrap items-center gap-3 text-sm">
            <span className="text-green-800">You have signed this version.</span>
            <button type="button" onClick={onWithdraw} className="text-stone-600 underline underline-offset-4">Withdraw my signature</button>
          </div>
        ) : a.toDiscuss > 0 ? (
          <p className="flex items-center gap-2 text-sm text-amber-900">
            <TriangleAlert className="size-4" aria-hidden="true" />
            Signing opens once every clause is agreed ({a.toDiscuss} still to discuss).
          </p>
        ) : (
          <form className="space-y-3"
            onSubmit={async (e) => {
              e.preventDefault();
              if (!matches || !localHash) return;
              setPending(true);
              const r = await onSign(typedName, localHash.hash);
              setPending(false);
              setNameError(r.nameError);
              if (r.ok) {
                setTypedName("");
                setConsent(false);
              }
            }}>
            <div className="max-w-md">
              <TextField label="Type your full name to sign" value={typedName} onChange={setTypedName} maxLength={100} required
                error={nameError} hint={me ? <>Exactly as on your account: <strong>{me.displayName}</strong></> : undefined} autoComplete="name" />
            </div>
            <label className="flex items-start gap-2 text-sm text-stone-800">
              <input type="checkbox" checked={consent} onChange={(e) => setConsent(e.target.checked)} className="mt-0.5 size-4 accent-brand-700" required />
              <span>
                I have read version {a.revision} of this agreement and agree to follow it. I understand this is an electronic
                acknowledgement between us, recorded with my typed name, the time and the text&apos;s fingerprint.
              </span>
            </label>
            <button type="submit" disabled={pending || !consent || !matches} className="rounded-md bg-brand-700 px-4 py-2 font-medium text-white disabled:opacity-50">
              {pending ? "Signing…" : `Sign version ${a.revision}`}
            </button>
          </form>
        )}
      </div>

      <p className="text-xs text-stone-500">
        An electronic acknowledgement between roommates. It is not Aadhaar eSign, not stamped or registered, and does not
        replace your rental agreement with the owner. Any change to the agreement clears every signature.
      </p>
    </section>
  );
}
