"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { FormMessage, SubmitButton } from "@/components/form";
import { api, errorMessage } from "@/lib/api";
import { ROLE_HOME, useAuth } from "@/lib/auth";
import type { CurrentUser, Role } from "@/lib/types";

/** B1: after a first "Continue with Google", the person chooses whether they are a student or an owner. */
export default function GoogleWelcome() {
  const router = useRouter();
  const { setUser } = useAuth();
  const [pending, setPending] = useState<{ email: string; name: string | null } | null>(null);
  const [missing, setMissing] = useState(false);
  const [role, setRole] = useState<Role>("STUDENT");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api<{ email: string; name: string | null }>("/api/v1/auth/google/pending").then(setPending).catch(() => setMissing(true));
  }, []);

  async function finish(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const user = await api<CurrentUser>("/api/v1/auth/google/complete", { method: "POST", json: { role } });
      setUser(user);
      router.push(ROLE_HOME[user.role]);
    } catch (e) {
      setError(errorMessage(e));
      setSaving(false);
    }
  }

  if (missing) {
    return (
      <div className="mt-6 space-y-4">
        <FormMessage kind="error">This page is for finishing a Google sign-in. Please start again.</FormMessage>
        <Link href="/login" className="text-brand-700 underline underline-offset-4">Back to log in</Link>
      </div>
    );
  }
  if (!pending) return <p className="mt-6 text-stone-600">Loading…</p>;
  return (
    <form onSubmit={finish} className="mt-6 space-y-5" noValidate>
      <p className="text-stone-700">
        Google has confirmed <strong>{pending.email}</strong>. How will you use CampusNest?
      </p>
      {error && <FormMessage kind="error">{error}</FormMessage>}
      <fieldset className="space-y-2">
        <legend className="sr-only">I am</legend>
        {([["STUDENT", "I am a student looking for a place to stay"], ["OWNER", "I offer accommodation (owner, PG or hostel)"]] as const).map(([value, label]) => (
          <label key={value} className={`flex cursor-pointer items-center gap-3 rounded-md border px-4 py-3 ${role === value ? "border-brand-700 bg-brand-50" : "border-stone-300 bg-surface"}`}>
            <input type="radio" name="role" value={value} checked={role === value} onChange={() => setRole(value)} />
            <span className="text-stone-800">{label}</span>
          </label>
        ))}
      </fieldset>
      <SubmitButton pending={saving}>Create my account</SubmitButton>
    </form>
  );
}
