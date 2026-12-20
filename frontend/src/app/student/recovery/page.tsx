import type { Metadata } from "next";
import { Suspense } from "react";
import RoleGate from "@/components/RoleGate";
import RecoveryCenter from "./RecoveryCenter";

export const metadata: Metadata = {
  title: "Plan B: when a place falls through · CampusNest",
};

export default function RecoveryPage() {
  return (
    <main className="mx-auto w-full max-w-page page-x py-10">
      <RoleGate allow={["STUDENT"]}>
        <Suspense fallback={<p className="text-stone-600">Loading…</p>}>
          <RecoveryCenter />
        </Suspense>
      </RoleGate>
    </main>
  );
}
