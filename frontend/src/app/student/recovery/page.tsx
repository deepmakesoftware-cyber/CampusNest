import RoleGate from "@/components/RoleGate";
import Recovery from "./Recovery";

export const metadata = { title: "Short stays" };

export default function RecoveryPage() {
  return (
    <main className="mx-auto w-full max-w-4xl px-4 py-8">
      <RoleGate allow={["STUDENT"]}><Recovery /></RoleGate>
    </main>
  );
}
