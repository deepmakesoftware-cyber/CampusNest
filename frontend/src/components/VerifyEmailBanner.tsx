"use client";

import { MailWarning } from "lucide-react";
import { useState } from "react";
import { api, errorMessage } from "@/lib/api";
import { useAuth } from "@/lib/auth";

/** B4: asks a logged-in person with an unconfirmed email to confirm it, with a "send again" button. */
export default function VerifyEmailBanner() {
  const { state } = useAuth();
  const [note, setNote] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  if (state.status !== "authenticated" || state.user.emailVerified) return null;

  async function resend() {
    setPending(true);
    try {
      await api<void>("/api/v1/users/me/verification-email", { method: "POST" });
      setNote("Sent. The link works for 24 hours; check your spam folder too.");
    } catch (e) {
      setNote(errorMessage(e));
    } finally {
      setPending(false);
    }
  }

  return (
    <div className="flex flex-wrap items-start gap-3 rounded-xl border border-amber-300 bg-amber-50 p-4 text-amber-950">
      <MailWarning className="mt-0.5 h-5 w-5 flex-none" aria-hidden="true" />
      <div className="min-w-0 flex-1">
        <p className="font-semibold">Please confirm your email address</p>
        <p className="text-sm">We sent a link to {state.user.email}. Confirming it lets you reset your password if you forget it.</p>
        {note && <p className="mt-1 text-sm" role="status">{note}</p>}
      </div>
      <button type="button" onClick={resend} disabled={pending}
        className="rounded-md border border-amber-400 bg-surface px-3 py-1.5 text-sm font-medium hover:bg-amber-100 disabled:opacity-60">
        {pending ? "Sending…" : "Send the link again"}
      </button>
    </div>
  );
}
