import { Suspense } from "react";
import RoleGate from "@/components/RoleGate";
import Agreement from "./Agreement";

export const metadata = { title: "Roommate agreement" };

export default function AgreementPage() {
  return (
    <main className="mx-auto w-full max-w-3xl px-4 py-8">
      <RoleGate allow={["STUDENT"]}>
        <Suspense fallback={<p>Loading agreement…</p>}><Agreement /></Suspense>
      </RoleGate>
    </main>
  );
}
