import type { Metadata } from "next";
import RoleGate from "@/components/RoleGate";
import AgreementList from "./AgreementList";

export const metadata: Metadata = {
  title: "Roommate agreements · CampusNest",
};

export default function AgreementsPage() {
  return (
    <main className="mx-auto w-full max-w-reading page-x py-10">
      <RoleGate allow={["STUDENT"]}>
        <AgreementList />
      </RoleGate>
    </main>
  );
}
