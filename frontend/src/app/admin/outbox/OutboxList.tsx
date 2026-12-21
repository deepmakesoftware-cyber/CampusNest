"use client";

import { useEffect, useState } from "react";
import { FormMessage } from "@/components/form";
import { api, errorMessage } from "@/lib/api";
import type { OutboxEmail } from "@/lib/types";

/** B3/B4: emails CampusNest sent. In the local demo (no SMTP server) the full email is shown here. */
export default function OutboxList() {
  const [data, setData] = useState<{ sendsRealEmail: boolean; emails: OutboxEmail[] } | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api<{ sendsRealEmail: boolean; emails: OutboxEmail[] }>("/api/v1/admin/outbox").then(setData).catch((e) => setError(errorMessage(e)));
  }, []);

  if (error) return <FormMessage kind="error">{error}</FormMessage>;
  if (!data) return <p className="text-stone-600">Loading…</p>;
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-stone-900">Emails</h1>
        <p className="mt-1 text-stone-600">
          {data.sendsRealEmail
            ? "Real emails are being sent. Only who, what and when is kept here, never the links."
            : "No email server is set up (local demo), so nothing leaves this computer. Each email is shown here instead, with its link. Set up SMTP in .env to send real email."}
        </p>
      </div>
      {data.emails.length === 0 && <p className="text-stone-600">No emails yet.</p>}
      <ul className="space-y-3">
        {data.emails.map((e) => (
          <li key={e.id} className="rounded-lg border border-stone-200 bg-surface p-4">
            <div className="flex flex-wrap items-baseline justify-between gap-2">
              <p className="font-medium text-stone-900">{e.subject}</p>
              <p className="text-xs text-stone-500">{new Date(e.createdAt).toLocaleString("en-IN")}</p>
            </div>
            <p className="text-sm text-stone-600">
              To {e.to}
              {e.sentAt && " · sent"}
              {e.failure && <span className="text-red-700"> · not sent: {e.failure}</span>}
            </p>
            {e.body && <pre className="mt-2 overflow-x-auto whitespace-pre-wrap rounded bg-stone-50 p-3 font-mono text-xs text-stone-800">{e.body}</pre>}
          </li>
        ))}
      </ul>
    </div>
  );
}
