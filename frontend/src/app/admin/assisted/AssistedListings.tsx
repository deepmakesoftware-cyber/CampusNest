"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import ListingStatusBadge from "@/components/ListingStatusBadge";
import { FormMessage, SubmitButton, TextField } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";
import type { AssistedListing } from "@/lib/types";

/**
 * B7: CampusNest staff prepare a listing for an owner who is not comfortable doing it themselves (e.g. on a
 * phone call). The owner is emailed; only the owner can submit the listing for review.
 */
export default function AssistedListings() {
  const router = useRouter();
  const [items, setItems] = useState<AssistedListing[] | null>(null);
  const [ownerName, setOwnerName] = useState("");
  const [ownerEmail, setOwnerEmail] = useState("");
  const [ownerPhone, setOwnerPhone] = useState("");
  const [title, setTitle] = useState("");
  const [consentNote, setConsentNote] = useState("");
  const [agreed, setAgreed] = useState(false);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    api<AssistedListing[]>("/api/v1/admin/assisted-listings").then(setItems).catch((e) => setError(errorMessage(e)));
  }, []);

  async function create(event: FormEvent) {
    event.preventDefault();
    setPending(true);
    setError(null);
    setFieldErrors({});
    try {
      const made = await api<AssistedListing>("/api/v1/admin/assisted-listings", {
        method: "POST",
        json: { ownerName, ownerEmail, ownerPhone, title, consentNote, ownerAgreed: agreed },
      });
      router.push(`/admin/assisted/${made.id}`);
    } catch (e) {
      setError(errorMessage(e));
      if (e instanceof ApiError) setFieldErrors(e.fields);
      setPending(false);
    }
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold text-stone-900">Listings for owners</h1>
        <p className="mt-1 max-w-3xl text-stone-600">
          Prepare a listing for an owner who asked for help, for example over the phone. The owner gets an email
          (with a link to set a password if they have no account yet) and must check and submit the listing themselves.
          Nothing is shown to students before that and a normal review.
        </p>
      </div>

      <form onSubmit={create} className="space-y-4 rounded-lg border border-stone-200 bg-surface p-5" noValidate>
        <h2 className="text-lg font-semibold text-stone-900">Prepare a new listing</h2>
        {error && <FormMessage kind="error">{error}</FormMessage>}
        <div className="grid gap-4 sm:grid-cols-3">
          <TextField label="Owner's name" value={ownerName} onChange={setOwnerName} maxLength={60} error={fieldErrors.ownerName} />
          <TextField label="Owner's email" type="email" value={ownerEmail} onChange={setOwnerEmail} error={fieldErrors.ownerEmail}
            hint="An existing owner account is used if there is one." />
          <TextField label="Owner's phone (optional)" type="tel" value={ownerPhone} onChange={setOwnerPhone} error={fieldErrors.ownerPhone} />
        </div>
        <TextField label="Listing title" value={title} onChange={setTitle} maxLength={120} error={fieldErrors.title} placeholder="e.g. Rao Family PG, Matunga East" />
        <TextField label="How the owner agreed" value={consentNote} onChange={setConsentNote} maxLength={300} error={fieldErrors.consentNote}
          placeholder="e.g. Agreed by phone on 21 Dec at 4 pm" />
        <label className="flex items-start gap-2 text-sm text-stone-800">
          <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} className="mt-1 h-4 w-4" />
          The owner asked CampusNest to prepare this listing and agreed to receive an email about it.
        </label>
        {fieldErrors.ownerAgreed && <p className="text-sm text-red-700">Please confirm that the owner agreed.</p>}
        <SubmitButton pending={pending}>Create the draft</SubmitButton>
      </form>

      <section>
        <h2 className="text-lg font-semibold text-stone-900">Prepared so far</h2>
        {!items ? (
          <p className="mt-2 text-stone-600">Loading…</p>
        ) : items.length === 0 ? (
          <p className="mt-2 text-stone-600">None yet.</p>
        ) : (
          <ul className="mt-3 divide-y divide-stone-200 rounded-lg border border-stone-200 bg-surface">
            {items.map((i) => (
              <li key={i.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-3">
                <div>
                  <p className="flex flex-wrap items-center gap-2 font-medium text-stone-900">{i.title} <ListingStatusBadge status={i.status} /></p>
                  <p className="text-sm text-stone-600">
                    For {i.ownerName} ({i.ownerEmail}) · prepared {new Date(i.preparedAt).toLocaleDateString("en-IN")}
                    {i.preparedBy && ` by ${i.preparedBy}`} · {i.consentNote}
                  </p>
                </div>
                {i.staffCanEdit ? (
                  <Link href={`/admin/assisted/${i.id}`} className="rounded-md border border-stone-300 px-3 py-1.5 text-sm font-medium hover:bg-stone-50">Edit draft</Link>
                ) : (
                  <span className="text-sm text-stone-500">The owner has submitted it</span>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
