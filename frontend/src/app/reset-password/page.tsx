import type { Metadata } from "next";
import { Suspense } from "react";
import ResetPasswordForm from "./ResetPasswordForm";

export const metadata: Metadata = {
  title: "Choose a new password · CampusNest",
};

export default function ResetPasswordPage() {
  return (
    <main className="mx-auto w-full max-w-md px-4 py-12">
      <h1 className="text-2xl font-semibold text-stone-900">Choose a new password</h1>
      <p className="mt-1 text-stone-600">After this, every device that was logged in to your account is logged out.</p>
      {/* reads ?token= from the URL, which Cache Components requires inside <Suspense> */}
      <Suspense fallback={null}>
        <ResetPasswordForm />
      </Suspense>
    </main>
  );
}
