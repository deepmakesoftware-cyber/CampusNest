"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { FormMessage, SubmitButton, TextField } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";

/** B3: the page the reset email links to. */
export default function ResetPasswordForm() {
  const token = useSearchParams().get("token") ?? "";
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [pending, setPending] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setFieldErrors({});
    if (password !== confirm) {
      setFieldErrors({ confirm: "does not match the new password" });
      return;
    }
    setPending(true);
    try {
      await api<void>("/api/v1/auth/password-reset/confirm", { method: "POST", json: { token, newPassword: password } });
      setDone(true);
    } catch (e) {
      setError(errorMessage(e));
      if (e instanceof ApiError) setFieldErrors(e.fields);
    } finally {
      setPending(false);
    }
  }

  if (!token) {
    return (
      <div className="mt-8 space-y-4">
        <FormMessage kind="error">This page needs the link from the email. Please open the link again, or ask for a new one.</FormMessage>
        <Link href="/forgot-password" className="text-brand-700 underline underline-offset-4">Ask for a new link</Link>
      </div>
    );
  }
  if (done) {
    return (
      <div className="mt-8 space-y-4">
        <FormMessage kind="success">Your password is changed. You can log in with it now.</FormMessage>
        <Link href="/login" className="text-brand-700 underline underline-offset-4">Log in</Link>
      </div>
    );
  }
  return (
    <form onSubmit={handleSubmit} className="mt-8 space-y-4" noValidate>
      {error && (
        <FormMessage kind="error">
          {error}{" "}
          {fieldErrors.token && <Link href="/forgot-password" className="underline underline-offset-4">Ask for a new link</Link>}
        </FormMessage>
      )}
      <TextField label="New password" type="password" value={password} onChange={setPassword} autoComplete="new-password" maxLength={72} hint="At least 8 characters." error={fieldErrors.newPassword} />
      <TextField label="Type it again" type="password" value={confirm} onChange={setConfirm} autoComplete="new-password" maxLength={72} error={fieldErrors.confirm} />
      <SubmitButton pending={pending}>Save new password</SubmitButton>
    </form>
  );
}
