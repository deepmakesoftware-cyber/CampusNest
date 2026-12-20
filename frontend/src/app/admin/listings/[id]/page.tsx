import type { Metadata } from "next";
import { Suspense } from "react";
import RoleGate from "@/components/RoleGate";
import AdminListingReview from "./AdminListingReview";

export const metadata: Metadata = {
  title: "Review listing · CampusNest admin",
};

export default function AdminListingReviewPage() {
  return (
    <main className="mx-auto w-full max-w-page page-x py-10">
      <RoleGate allow={["ADMIN"]}>
        <Suspense fallback={<p className="text-stone-600">Loading…</p>}>
          <AdminListingReview />
        </Suspense>
      </RoleGate>
    </main>
  );
}
