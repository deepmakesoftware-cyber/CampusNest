import type { Metadata } from "next";
import RoleGate from "@/components/RoleGate";
import RailAdmin from "./RailAdmin";

export const metadata: Metadata = {
  title: "Train times · CampusNest admin",
};

export default function RailPage() {
  return (
    <main className="mx-auto w-full max-w-page page-x py-10">
      <RoleGate allow={["ADMIN"]}>
        <RailAdmin />
      </RoleGate>
    </main>
  );
}
