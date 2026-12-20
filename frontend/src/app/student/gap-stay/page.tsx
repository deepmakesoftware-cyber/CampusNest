import type { Metadata } from "next";
import { Suspense } from "react";
import RoleGate from "@/components/RoleGate";
import GapStayPlanner from "./GapStayPlanner";

export const metadata: Metadata = {
  title: "Gap-stay planner · CampusNest",
};

// Dates and the listing come from the URL (?listingId=&roomId=&arriveOn=&moveInOn=), read inside <Suspense>.
export default function GapStayPage() {
  return (
    <main className="mx-auto w-full max-w-reading page-x py-10">
      <RoleGate allow={["STUDENT"]}>
        <Suspense fallback={<p className="text-stone-600">Loading…</p>}>
          <GapStayPlanner />
        </Suspense>
      </RoleGate>
    </main>
  );
}
