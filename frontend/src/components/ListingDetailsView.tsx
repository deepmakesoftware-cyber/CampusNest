"use client";

import { ExceptionBadges } from "@/components/AmenityExceptions";
import { ListingGallery } from "./ListingMedia";
import LocationMap from "@/components/LocationMap";
import {
  CHARGE_FREQUENCY_LABELS,
  CHARGE_TYPE_LABELS,
  GENDER_POLICY_LABELS,
  PROPERTY_TYPE_LABELS,
  ROOM_TYPE_LABELS,
  STATUS_LABELS,
  formatDate,
  formatDateTime,
  formatRupees,
} from "@/lib/listingLabels";
import type { ListingContent, StatusChangeView } from "@/lib/types";

// Read-only presentation of a listing, shared by the owner, admin review and public listing pages.

export default function ListingDetailsView({ listing, hideTitle = false }: { listing: ListingContent; hideTitle?: boolean }) {
  const bills = listing.charges.reduce((sum, c) =>
    c.mandatory && c.frequency === "MONTHLY" ? sum + c.amount : sum, 0);
  return (
    <div className="space-y-6">
      <ListingGallery images={listing.images} title={listing.title} />
      <section>
        {!hideTitle && <h2 className="text-xl font-semibold text-slate-900">{listing.title}</h2>}
        <ExceptionBadges value={listing.amenityExceptions} />
        <p className="mt-1 text-sm text-slate-600">
          {PROPERTY_TYPE_LABELS[listing.propertyType]} · {GENDER_POLICY_LABELS[listing.genderPolicy]}
          {!hideTitle && listing.sampleData && <span className="ml-2 rounded bg-slate-100 px-1.5 py-0.5 text-xs text-slate-700">Sample listing</span>}
        </p>
        {listing.minimumStayDays != null && (
          <p className="mt-2 text-sm font-medium text-teal-800">{listing.minimumStayDays
            ? "Temporary stays from " + listing.minimumStayDays + " days · Confirm dates and rates with the owner."
            : "Temporary stays unavailable"}</p>
        )}
        {listing.description && <p className="mt-3 whitespace-pre-line text-slate-700">{listing.description}</p>}
      </section>

      <section>
        <h3 className="font-semibold text-slate-900">Location</h3>
        <p className="mt-1 text-slate-700">
          {[listing.addressLine, listing.locality, listing.city, listing.pincode].filter(Boolean).join(", ") || "Not provided"}
        </p>
        {listing.latitude !== null && listing.longitude !== null && (
          <div className="mt-3">
            <LocationMap latitude={listing.latitude} longitude={listing.longitude} label={`Map showing the location of ${listing.title}`} />
          </div>
        )}
      </section>

      <section>
        <h3 className="font-semibold text-slate-900">Rooms and rent</h3>
        <p className="mt-1 text-sm text-slate-600">Rates are per person. They include the monthly charges listed as compulsory. Other bills may be extra.</p>
        {listing.rooms.length === 0 ? (
          <p className="mt-1 text-slate-600">No rooms added.</p>
        ) : (
          <ul className="mt-3 grid gap-3 sm:grid-cols-2">
            {listing.rooms.map((r) => (
              <li key={r.id} className="rounded-2xl border border-teal-900/10 bg-teal-50/50 p-4 text-sm">
                <h4 className="font-semibold">{ROOM_TYPE_LABELS[r.roomType]} · {r.sharingCapacity} per room</h4>
                <p className="mt-1 text-slate-600">{r.bedsAvailable} of {r.bedsTotal} beds free</p>
                <dl className="mt-4 grid grid-cols-[1fr_auto] gap-y-2 tabular-nums">
                  <dt>Base rent</dt><dd>{formatRupees(r.monthlyRent)}</dd>
                  <dt>Monthly bills</dt><dd>{formatRupees(bills)}</dd>
                  <dt className="font-semibold text-teal-900">Monthly total</dt>
                  <dd className="font-semibold text-teal-900">{formatRupees(r.monthlyRent + bills)}</dd>
                  <dt>Deposit</dt><dd>{r.securityDeposit !== null ? formatRupees(r.securityDeposit) : "—"}</dd>
                </dl>
              </li>
            ))}
          </ul>
        )}
        <p className="mt-2 text-xs text-slate-500">Availability last confirmed by owner: {formatDate(listing.lastConfirmedAt)}</p>
      </section>

      <section>
        <h3 className="font-semibold text-slate-900">Extra charges</h3>
        {listing.charges.length === 0 ? (
          <p className="mt-1 text-slate-600">None disclosed.</p>
        ) : (
          <ul className="mt-1 space-y-1 text-slate-700">
            {listing.charges.map((c, i) => (
              <li key={i}>
                {CHARGE_TYPE_LABELS[c.chargeType]}
                {c.description && ` (${c.description})`}: {formatRupees(c.amount)} {CHARGE_FREQUENCY_LABELS[c.frequency]}
                {!c.mandatory && <span className="text-slate-500"> · optional</span>}
              </li>
            ))}
          </ul>
        )}
      </section>

      <section>
        <h3 className="font-semibold text-slate-900">Amenities</h3>
        <ul className="mt-2 grid gap-x-6 gap-y-1 text-sm sm:grid-cols-2">
          {listing.amenities.map((a) => (
            <li key={a.amenityId} className="flex justify-between gap-3 border-b border-slate-100 py-1">
              <span className="text-slate-700">{a.name}</span>
              <span className={a.available === true ? "text-green-700" : a.available === false ? "rounded-lg bg-amber-50 px-2 font-medium text-amber-900" : "text-amber-700"}>
                {a.available === true ? "Yes" : a.available === false ? "No" : "Not specified"}
              </span>
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}

export function StatusHistory({ history }: { history: StatusChangeView[] }) {
  return (
    <ol className="space-y-3 text-sm">
      {history.map((h, i) => (
        <li key={i} className="border-l-2 border-slate-200 pl-3">
          <div className="text-slate-900">
            {h.fromStatus ? `${STATUS_LABELS[h.fromStatus]} → ` : "Created as "}
            <span className="font-medium">{STATUS_LABELS[h.toStatus]}</span>
          </div>
          <div className="text-xs text-slate-500">
            {formatDateTime(h.at)}
            {h.actorRole && ` · by ${h.actorRole === "ADMIN" ? "administrator" : "owner"}`}
          </div>
          {h.reason && <p className="mt-1 text-slate-700">“{h.reason}”</p>}
        </li>
      ))}
    </ol>
  );
}
