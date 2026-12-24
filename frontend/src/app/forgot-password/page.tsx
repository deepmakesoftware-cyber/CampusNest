import type { Metadata } from "next";
import { Suspense } from "react";
import ForgotPasswordForm from "./ForgotPasswordForm";

export const metadata: Metadata = {
  title: "Forgot password · CampusNest",
};

export default function ForgotPasswordPage() {
  return (
    <main className="mx-auto w-full max-w-md px-4 py-12">
      <h1 className="text-2xl font-semibold text-stone-900">Forgot your password?</h1>
      <p className="mt-1 text-stone-600">Type your account&apos;s email and we will send you a link to choose a new one.</p>
      {/* reads ?email= from the URL, which Cache Components requires inside <Suspense> */}
      <Suspense fallback={null}>
        <ForgotPasswordForm />
      </Suspense>
    </main>
  );
}
