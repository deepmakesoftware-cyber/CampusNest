"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { FormMessage, SubmitButton, TextField } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";

/** B3. The answer is the same whether or not the email has an account. */
export default function ForgotPasswordForm() {
  // Starts with the email typed on the login page, so the link goes where the person expects.
  const [email, setEmail] = useState(useSearchParams().get("email") ?? "");
  const [pending, setPending] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldError, setFieldError] = useState<string | undefined>();

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setPending(true);
    setError(null);
    setFieldError(undefined);
    try {
      await api<void>("/api/v1/auth/password-reset/request", { method: "POST", json: { email } });
      setSent(true);
    } catch (e) {
      setError(errorMessage(e));
      if (e instanceof ApiError) setFieldError(e.fields.email);
    } finally {
      setPending(false);
    }
  }

  if (sent) {
    return (
      <div className="mt-8 space-y-4">
        <FormMessage kind="success">
          If an account uses {email}, we have sent it a link. It works once, for 30 minutes. Check your spam folder too.
        </FormMessage>
        <Link href="/login" className="text-brand-700 underline underline-offset-4">Back to log in</Link>
      </div>
    );
  }
  return (
    <form onSubmit={handleSubmit} className="mt-8 space-y-4" noValidate>
      {error && <FormMessage kind="error">{error}</FormMessage>}
      <TextField label="Email" type="email" value={email} onChange={setEmail} autoComplete="email" required error={fieldError} />
      <SubmitButton pending={pending}>Send me a link</SubmitButton>
    </form>
  );
}
