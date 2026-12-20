import { FRESHNESS_CLASSES, FRESHNESS_LABELS } from "@/lib/listingLabels";
import type { Freshness, VerificationStatus } from "@/lib/types";

// Small, honest trust indicators. The wording is deliberate: "reviewed" and "identity checked",
// never "safe" or "guaranteed" (see docs/ALGORITHMS.md, FR-3).

export function SampleBadge() {
  return (
    <span className="media-chip" title="Created for demonstration. Not a real property.">
      Sample listing
    </span>
  );
}

export function OwnerCheckedBadge({ status }: { status: VerificationStatus }) {
  if (status !== "VERIFIED") return null;
  return (
    <span
      className="inline-flex items-center gap-1 rounded-full bg-teal-50 px-2 py-1 text-xs font-medium text-teal-800"
      title="A CampusNest administrator checked this owner's identity. This is not a guarantee of the property's condition or safety."
    >
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinejoin="round" aria-hidden="true">
        <path d="M12 2 4 5v6q0 7 8 11 8-4 8-11V5Z" /><path d="m8 11 3 3 5-5" />
      </svg>
      Owner identity checked
    </span>
  );
}

export function FreshnessNote({ freshness }: { freshness: Freshness }) {
  return <span className={`text-xs ${FRESHNESS_CLASSES[freshness]}`}>{FRESHNESS_LABELS[freshness]}</span>;
}
