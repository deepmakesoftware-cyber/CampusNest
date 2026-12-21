import type { Metadata } from "next";
import RoleGate from "@/components/RoleGate";
import AssistedListings from "./AssistedListings";

export const metadata: Metadata = {
  title: "Listings for owners · CampusNest admin",
};

export default function AssistedPage() {
  return (
    <main className="mx-auto w-full max-w-page page-x py-10">
      <RoleGate allow={["ADMIN"]}>
        <AssistedListings />
      </RoleGate>
    </main>
  );
}
