import type { Metadata } from "next";
import { Suspense } from "react";
import RoleGate from "@/components/RoleGate";
import ListingEditor from "@/app/owner/listings/[id]/ListingEditor";

export const metadata: Metadata = {
  title: "Prepare a listing · CampusNest admin",
};

// B7: the owner's listing form, used by staff for a listing they prepare for an owner.
export default function AssistedListingPage() {
  return (
    <main className="mx-auto w-full max-w-reading page-x py-10">
      <RoleGate allow={["ADMIN"]}>
        <Suspense fallback={<p className="text-stone-600">Loading…</p>}>
          <ListingEditor assist />
        </Suspense>
      </RoleGate>
    </main>
  );
}
