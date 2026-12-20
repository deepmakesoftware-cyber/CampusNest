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
    <main className="mx-auto w-full max-w-5xl px-4 py-10">
      <RoleGate allow={["STUDENT"]}>
        <Suspense fallback={<p className="text-slate-600">Loading…</p>}>
          <GapStayPlanner />
        </Suspense>
      </RoleGate>
    </main>
  );
}
