"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState } from "react";
import { FormMessage } from "@/components/form";
import { api, errorMessage } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { CurrentUser } from "@/lib/types";

/**
 * B4: the page the verification email links to. It waits for a click instead of confirming on load,
 * because some email programs open links by themselves to check them.
 */
export default function VerifyEmail() {
  const token = useSearchParams().get("token") ?? "";
  const { state, setUser } = useAuth();
  const [status, setStatus] = useState<"idle" | "pending" | "done" | { error: string }>("idle");

  async function confirm() {
    setStatus("pending");
    try {
      await api<void>("/api/v1/auth/verify-email", { method: "POST", json: { token } });
      setStatus("done");
      if (state.status === "authenticated") setUser({ ...state.user, emailVerified: true } satisfies CurrentUser);
    } catch (e) {
      setStatus({ error: errorMessage(e) });
    }
  }

  if (!token) return <div className="mt-6"><FormMessage kind="error">This page needs the link from the email. Please open it again.</FormMessage></div>;
  if (status === "done") {
    return (
      <div className="mt-6 space-y-4">
        <FormMessage kind="success">Thank you: your email address is confirmed.</FormMessage>
        <Link href="/" className="text-brand-700 underline underline-offset-4">Go to CampusNest</Link>
      </div>
    );
  }
  return (
    <div className="mt-6 space-y-4">
      <p className="text-stone-600">Press the button to confirm that this email address is yours.</p>
      {typeof status === "object" && (
        <FormMessage kind="error">{status.error} You can send a new link from your account page.</FormMessage>
      )}
      <button type="button" onClick={confirm} disabled={status === "pending"}
        className="rounded-md bg-brand-700 px-5 py-2.5 font-semibold text-white hover:bg-brand-800 disabled:opacity-60">
        {status === "pending" ? "Confirming…" : "Confirm my email"}
      </button>
    </div>
  );
}
