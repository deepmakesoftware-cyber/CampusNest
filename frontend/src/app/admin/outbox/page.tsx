import type { Metadata } from "next";
import RoleGate from "@/components/RoleGate";
import OutboxList from "./OutboxList";

export const metadata: Metadata = {
  title: "Emails · CampusNest admin",
};

export default function OutboxPage() {
  return (
    <main className="mx-auto w-full max-w-reading page-x py-10">
      <RoleGate allow={["ADMIN"]}>
        <OutboxList />
      </RoleGate>
    </main>
  );
}
