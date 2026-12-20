import type { Metadata } from "next";
import RoleGate from "@/components/RoleGate";
import HouseholdHub from "./HouseholdHub";

export const metadata: Metadata = {
  title: "Households · CampusNest",
};

export default function HouseholdsPage() {
  return (
    <main className="mx-auto w-full max-w-6xl px-4 py-10">
      <RoleGate allow={["STUDENT"]}>
        <HouseholdHub />
      </RoleGate>
    </main>
  );
}
