"use client";

import Link from "next/link";
import { ROLE_HOME, useAuth } from "@/lib/auth";

export default function HomeActions() {
  const { state } = useAuth();

  if (state.status === "authenticated") {
    return (
      <Link href={ROLE_HOME[state.user.role]} className="inline-block rounded-lg bg-brand-700 px-6 py-3 text-lg font-semibold text-white shadow-sm hover:bg-brand-800">
        Go to your dashboard
      </Link>
    );
  }
  return (
    <div className="flex flex-wrap gap-3">
      <Link href="/listings" className="inline-block rounded-lg bg-brand-700 px-6 py-3 text-lg font-semibold text-white shadow-sm hover:bg-brand-800">
        Browse accommodation
      </Link>
      <Link href="/register" className="inline-block rounded-lg border border-stone-300 bg-surface px-6 py-3 text-lg font-semibold text-stone-800 hover:bg-stone-50">
        Create a free account
      </Link>
    </div>
  );
}
