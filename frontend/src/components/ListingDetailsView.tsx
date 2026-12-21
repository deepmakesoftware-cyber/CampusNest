"use client";

import LocationMap from "@/components/LocationMap";
import {
  CHARGE_TYPE_LABELS,
  GENDER_POLICY_LABELS,
  PROPERTY_TYPE_LABELS,
  ROOM_TYPE_LABELS,
  STATUS_LABELS,
  formatDate,
  formatDateTime,
  formatRupees,
} from "@/lib/listingLabels";
import type { ReactNode } from "react";
import type { ChargeType, ListingContent, RoomView, StatusChangeView } from "@/lib/types";

// Read-only presentation of a listing, shared by the owner, admin review and public listing pages.

export default function ListingDetailsView({
  listing,
  hideTitle = false,
  roomExtra,
}: {
  listing: ListingContent;
  hideTitle?: boolean;
  /** Extra content under a room's availability, e.g. a "plan a gap stay" link on the student's view. */
  roomExtra?: (room: RoomView) => ReactNode;
}) {
  return (
    <div className="space-y-6">
      <section>
        {!hideTitle && <h2 className="text-xl font-semibold text-stone-900">{listing.title}</h2>}
        <p className="mt-1 text-sm text-stone-600">
          {PROPERTY_TYPE_LABELS[listing.propertyType]} · {GENDER_POLICY_LABELS[listing.genderPolicy]}
          {listing.sampleData && <span className="ml-2 rounded bg-purple-50 px-1.5 py-0.5 text-xs text-purple-800">Sample listing</span>}
        </p>
        {listing.description && <p translate="no" className="mt-3 whitespace-pre-line text-stone-700">{listing.description}</p>}
      </section>

      {listing.images.length > 0 && (
        <section>
          <h3 className="font-semibold text-stone-900">Photos</h3>
          <div className="mt-2 grid grid-cols-2 gap-2 sm:grid-cols-3">
            {listing.images.map((img) => (
              // Plain <img>: photos may be private (owner/admin only), so they must be loaded with the
              // user's own session cookie rather than through Next.js's server-side image optimizer.
              // eslint-disable-next-line @next/next/no-img-element
              <img key={img.id} src={img.url} alt={`Photo of ${listing.title}`} className="aspect-[4/3] w-full rounded-md border border-stone-200 object-cover" />
            ))}
          </div>
        </section>
      )}

      <section>
        <h3 className="font-semibold text-stone-900">Location</h3>
        <p className="mt-1 text-stone-700">
          {[listing.addressLine, listing.locality, listing.city, listing.pincode].filter(Boolean).join(", ") || "Not provided"}
        </p>
        {listing.latitude !== null && listing.longitude !== null && (
          <div className="mt-3">
            <LocationMap latitude={listing.latitude} longitude={listing.longitude} label={`Map showing the location of ${listing.title}`} />
          </div>
        )}
      </section>

      <section>
        <h3 className="font-semibold text-stone-900">Rooms and rent</h3>
        {listing.rooms.length === 0 ? (
          <p className="mt-1 text-stone-600">No rooms added.</p>
        ) : (
          <div className="mt-2 overflow-x-auto">
            <table className="min-w-full text-left text-sm">
              <thead className="text-stone-600">
                <tr>
                  <th scope="col" className="py-1 pr-4 font-medium">Room</th>
                  <th scope="col" className="py-1 pr-4 font-medium">Rent / month</th>
                  <th scope="col" className="py-1 pr-4 font-medium">Deposit</th>
                  <th scope="col" className="py-1 pr-4 font-medium">Free beds</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-stone-100">
                {listing.rooms.map((r) => (
                  <tr key={r.id}>
                    <td className="py-2 pr-4">{ROOM_TYPE_LABELS[r.roomType]} ({r.sharingCapacity} per room)</td>
                    <td className="py-2 pr-4">{formatRupees(r.monthlyRent)}</td>
                    <td className="py-2 pr-4">{r.securityDeposit !== null ? formatRupees(r.securityDeposit) : "—"}</td>
                    <td className="py-2 pr-4">
                      {r.bedsAvailable > 0 ? (
                        `${r.bedsAvailable} of ${r.bedsTotal}`
                      ) : (
                        <span>
                          <span className="font-medium text-amber-800">Full</span>
                          {r.nextFreeOn && <span className="text-stone-700"> · next bed free on {formatDate(r.nextFreeOn)}</span>}
                        </span>
                      )}
                      {roomExtra?.(r)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {listing.shortStay && (
          <p className="mt-2 rounded-md bg-brand-50 px-3 py-2 text-sm text-brand-900">
            <strong>Short stays accepted:</strong> {formatRupees(listing.shortStay.nightlyRate)} per night, minimum{" "}
            {listing.shortStay.minNights} {listing.shortStay.minNights === 1 ? "night" : "nights"}. Useful while you wait for a room elsewhere.
          </p>
        )}
        <p className="mt-2 text-xs text-stone-500">Availability last confirmed by owner: {formatDate(listing.lastConfirmedAt)}</p>
      </section>

      <MonthlyCost listing={listing} />

      <section>
        <h3 className="font-semibold text-stone-900">Amenities</h3>
        {(() => {
          const missing = listing.amenities.filter((a) => a.core && a.available === false);
          const conditional = listing.amenities.filter((a) => a.available === true && a.note);
          if (missing.length === 0 && conditional.length === 0) return null;
          return (
            <div className="mt-2 space-y-1 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
              {missing.length > 0 && <p><b>Not available here:</b> {missing.map((a) => a.name).join(", ")}.</p>}
              {conditional.length > 0 && <p><b>With conditions:</b> {conditional.map((a) => `${a.name} (${a.note})`).join("; ")}.</p>}
            </div>
          );
        })()}
        <ul className="mt-2 grid gap-x-6 gap-y-1 text-sm sm:grid-cols-2">
          {listing.amenities.map((a) => (
            <li key={a.amenityId} className="border-b border-stone-100 py-1">
              <div className="flex justify-between gap-3">
                <span className="text-stone-700">{a.name}</span>
                <span className={a.available === true ? (a.note ? "text-amber-700" : "text-green-700") : a.available === false ? "text-stone-500" : "text-amber-700"}>
                  {a.available === true ? (a.note ? "Yes, with a condition" : "Yes") : a.available === false ? "No" : "Not specified"}
                </span>
              </div>
              {a.note && <p className="text-xs text-stone-500">{a.note}</p>}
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
        <li key={i} className="border-l-2 border-stone-200 pl-3">
          <div className="text-stone-900">
            {h.fromStatus ? `${STATUS_LABELS[h.fromStatus]} → ` : "Created as "}
            <span className="font-medium">{STATUS_LABELS[h.toStatus]}</span>
          </div>
          <div className="text-xs text-stone-500">
            {formatDateTime(h.at)}
            {h.actorRole && ` · by ${h.actorRole === "ADMIN" ? "administrator" : "owner"}`}
          </div>
          {h.reason && <p className="mt-1 text-stone-700">“{h.reason}”</p>}
        </li>
      ))}
    </ol>
  );
}

const BILL_TYPES: ChargeType[] = ["ELECTRICITY", "FOOD", "MAINTENANCE", "WIFI", "WATER", "OTHER"];

/**
 * Rent and bills shown separately: what each room costs per month, every bill the owner lists (every tenant or
 * optional), one-time charges, and which common bills are not listed at all. Nothing is guessed.
 */
function MonthlyCost({ listing }: { listing: ListingContent }) {
  const monthly = listing.charges.filter((c) => c.frequency === "MONTHLY");
  const oneTime = listing.charges.filter((c) => c.frequency === "ONE_TIME");
  const compulsory = monthly.filter((c) => c.mandatory).reduce((sum, c) => sum + c.amount, 0);
  const optional = monthly.filter((c) => !c.mandatory).reduce((sum, c) => sum + c.amount, 0);
  const has = (code: string) => listing.amenities.some((a) => a.code === code && a.available === true);
  const unlisted = BILL_TYPES.filter((t) => t !== "OTHER" && !listing.charges.some((c) => c.chargeType === t));
  const unlistedText = (t: ChargeType) =>
    t === "FOOD" && has("MEALS") ? "Food: meals provided, no separate charge listed"
      : t === "WIFI" && has("WIFI") ? "Wi-Fi: provided, no separate charge listed"
        : `${CHARGE_TYPE_LABELS[t]}: not listed, ask the owner`;

  return (
    <section>
      <h3 className="font-semibold text-stone-900">Monthly cost: rent and bills</h3>
      {listing.rooms.length > 0 && (
        <div className="mt-2 overflow-x-auto">
          <table className="min-w-full text-left text-sm">
            <thead className="text-stone-600">
              <tr>
                <th scope="col" className="py-1 pr-4 font-medium">Room</th>
                <th scope="col" className="py-1 pr-4 font-medium">Rent</th>
                <th scope="col" className="py-1 pr-4 font-medium">Bills every tenant pays</th>
                <th scope="col" className="py-1 pr-4 font-medium">Total per month</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100">
              {listing.rooms.map((r) => (
                <tr key={r.id}>
                  <td className="py-2 pr-4">{ROOM_TYPE_LABELS[r.roomType]}</td>
                  <td className="py-2 pr-4">{formatRupees(r.monthlyRent)}</td>
                  <td className="py-2 pr-4">{compulsory > 0 ? formatRupees(compulsory) : "None listed"}</td>
                  <td className="py-2 pr-4 font-semibold">{formatRupees(r.monthlyRent + compulsory)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          {optional > 0 && <p className="mt-1 text-xs text-stone-500">Optional extras add up to {formatRupees(optional)} more per month if you choose them.</p>}
        </div>
      )}

      <div className="mt-3 grid gap-4 sm:grid-cols-2">
        <div>
          <h4 className="text-sm font-semibold text-stone-800">Bills listed by the owner</h4>
          {monthly.length === 0 ? (
            <p className="mt-1 text-sm text-stone-600">No monthly bills listed.</p>
          ) : (
            <ul className="mt-1 space-y-1 text-sm text-stone-700">
              {monthly.map((c, i) => (
                <li key={i} className="flex justify-between gap-3 border-b border-stone-100 pb-1">
                  <span>{CHARGE_TYPE_LABELS[c.chargeType]}{c.description && ` (${c.description})`}</span>
                  <span>{formatRupees(c.amount)}/month <span className="text-stone-500">· {c.mandatory ? "every tenant" : "optional"}</span></span>
                </li>
              ))}
            </ul>
          )}
          {oneTime.length > 0 && (
            <p className="mt-2 text-sm text-stone-700">
              One-time: {oneTime.map((c) => `${CHARGE_TYPE_LABELS[c.chargeType]}${c.description ? ` (${c.description})` : ""} ${formatRupees(c.amount)}`).join("; ")}
            </p>
          )}
        </div>
        {unlisted.length > 0 && (
          <div>
            <h4 className="text-sm font-semibold text-stone-800">Not in the list above</h4>
            <ul className="mt-1 space-y-1 text-sm text-stone-600">
              {unlisted.map((t) => <li key={t}>{unlistedText(t)}</li>)}
            </ul>
          </div>
        )}
      </div>
    </section>
  );
}
