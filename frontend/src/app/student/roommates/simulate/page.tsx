import type { Metadata } from "next";
import { Suspense } from "react";
import RoleGate from "@/components/RoleGate";
import ConflictSimulator from "./ConflictSimulator";

export const metadata: Metadata = {
  title: "Simulate a week together · CampusNest",
};

// The other student and any "what if" changes come from the URL (?with=&sleep=&study=&guests=&cleanliness=).
export default function SimulatePage() {
  return (
    <main className="mx-auto w-full max-w-page page-x py-10">
      <RoleGate allow={["STUDENT"]}>
        <Suspense fallback={<p className="text-stone-600">Loading…</p>}>
          <ConflictSimulator />
        </Suspense>
      </RoleGate>
    </main>
  );
}
