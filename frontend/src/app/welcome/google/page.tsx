import type { Metadata } from "next";
import GoogleWelcome from "./GoogleWelcome";

export const metadata: Metadata = {
  title: "Welcome · CampusNest",
};

export default function GoogleWelcomePage() {
  return (
    <main className="mx-auto w-full max-w-lg px-4 py-12">
      <h1 className="text-2xl font-semibold text-stone-900">One more step</h1>
      <GoogleWelcome />
    </main>
  );
}
