import type { Metadata } from "next";
import { Suspense } from "react";
import VerifyEmail from "./VerifyEmail";

export const metadata: Metadata = {
  title: "Confirm your email · CampusNest",
};

export default function VerifyEmailPage() {
  return (
    <main className="mx-auto w-full max-w-md px-4 py-12">
      <h1 className="text-2xl font-semibold text-stone-900">Confirm your email address</h1>
      {/* reads ?token= from the URL, which Cache Components requires inside <Suspense> */}
      <Suspense fallback={null}>
        <VerifyEmail />
      </Suspense>
    </main>
  );
}
