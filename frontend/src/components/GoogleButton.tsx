"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";

/** B1: shown only when Google sign-in is set up on the server. A full page visit, because Google redirects back. */
export default function GoogleButton() {
  const [enabled, setEnabled] = useState(false);
  useEffect(() => {
    api<{ enabled: boolean }>("/api/v1/auth/google").then((s) => setEnabled(s.enabled)).catch(() => setEnabled(false));
  }, []);
  if (!enabled) return null;
  return (
    <div className="mt-6">
      <a href="/oauth2/authorization/google"
        className="flex w-full items-center justify-center gap-2 rounded-md border border-stone-300 bg-surface px-4 py-2.5 font-medium text-stone-800 hover:bg-stone-50">
        <span aria-hidden="true" className="text-lg font-bold text-brand-700">G</span> Continue with Google
      </a>
      <p className="mt-3 text-center text-sm text-stone-500">or with your email and password</p>
    </div>
  );
}
