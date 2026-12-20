"use client";

import Link from "next/link";
import { ROLE_HOME, useAuth } from "@/lib/auth";

export default function HomeActions() {
  const { state } = useAuth();

  if (state.status === "authenticated") {
    return (
      <Link href={ROLE_HOME[state.user.role]} className="inline-block rounded-lg bg-teal-700 px-6 py-3 text-lg font-semibold text-white shadow-sm hover:bg-teal-800">
        Go to your dashboard
      </Link>
    );
  }
  return (
    <div className="flex flex-wrap gap-3">
      <Link href="/listings" className="inline-block rounded-lg bg-teal-700 px-6 py-3 text-lg font-semibold text-white shadow-sm hover:bg-teal-800">
        Browse accommodation
      </Link>
      <Link href="/register" className="inline-block rounded-lg border border-slate-300 bg-white px-6 py-3 text-lg font-semibold text-slate-800 hover:bg-slate-50">
        Create a free account
      </Link>
    </div>
  );
}
