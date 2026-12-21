import type { Metadata } from "next";
import GoogleButton from "@/components/GoogleButton";
import RegisterForm from "./RegisterForm";

export const metadata: Metadata = {
  title: "Create account · CampusNest",
};

export default function RegisterPage() {
  return (
    <main className="mx-auto w-full max-w-lg px-4 py-12">
      <h1 className="text-2xl font-semibold text-stone-900">Create your account</h1>
      <p className="mt-1 text-stone-600">Free for students and accommodation providers.</p>
      <GoogleButton />
      <RegisterForm />
    </main>
  );
}
