import type { Metadata } from "next";
import { Suspense } from "react";
import RoleGate from "@/components/RoleGate";
import AgreementEditor from "./AgreementEditor";

export const metadata: Metadata = {
  title: "Roommate agreement · CampusNest",
};

export default function AgreementPage() {
  return (
    <main className="mx-auto w-full max-w-5xl px-4 py-10 print:max-w-none print:p-0">
      <RoleGate allow={["STUDENT"]}>
        <Suspense fallback={<p className="text-slate-600">Loading…</p>}>
          <AgreementEditor />
        </Suspense>
      </RoleGate>
    </main>
  );
}
