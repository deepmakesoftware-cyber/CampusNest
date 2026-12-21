import type { Metadata } from "next";
import { Suspense } from "react";
import GoogleButton from "@/components/GoogleButton";
import GoogleNotice from "@/components/GoogleNotice";
import LoginForm from "./LoginForm";

export const metadata: Metadata = {
  title: "Log in · CampusNest",
};

export default function LoginPage() {
  return (
    <main className="mx-auto w-full max-w-md px-4 py-12">
      <h1 className="text-2xl font-semibold text-stone-900">Log in</h1>
      <p className="mt-1 text-stone-600">Welcome back to CampusNest.</p>
      {/* reads ?google= from the URL, which Cache Components requires inside <Suspense> */}
      <Suspense fallback={null}>
        <GoogleNotice />
      </Suspense>
      <GoogleButton />
      <LoginForm />
    </main>
  );
}
