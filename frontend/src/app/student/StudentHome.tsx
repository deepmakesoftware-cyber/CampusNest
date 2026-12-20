"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { FormMessage } from "@/components/form";
import { api, errorMessage } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { StudentProfile } from "@/lib/types";

export default function StudentHome() {
  const { state } = useAuth();
  const [profile, setProfile] = useState<StudentProfile | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api<StudentProfile>("/api/v1/student/profile")
      .then(setProfile)
      .catch((e) => setError(errorMessage(e)));
  }, []);

  const name = state.status === "authenticated" ? state.user.displayName : "";

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-slate-900">Hi, {name}</h1>
        <p className="mt-1 text-slate-600">Pick up your search or catch up on messages.</p>
      </div>

      {error && <FormMessage kind="error">{error}</FormMessage>}

      <Link href="/student/recovery" className="block rounded-xl bg-teal-900 p-5 text-white">
        <span className="text-xs font-semibold uppercase tracking-widest text-teal-200">Short stays</span>
        <span className="mt-2 block text-xl font-semibold">Need to move out soon?</span>
        <span className="mt-1 block text-sm text-teal-50">Track your deadline and find a 15–30 day stay.</span>
      </Link>

      {profile && (
        <section className="rounded-lg border border-slate-200 bg-white p-5 sm:p-6">
          <h2 className="text-lg font-semibold text-slate-900">Your college</h2>
          {profile.collegeName ? (
            <p className="mt-2 text-slate-700">
              {profile.collegeName}
              {profile.course && ` · ${profile.course}`}
              {profile.yearOfStudy && ` · Year ${profile.yearOfStudy}`}
            </p>
          ) : (
            <p className="mt-2 text-slate-700">
              You haven&apos;t chosen your college yet. CampusNest needs it to estimate commute times.{" "}
              <Link href="/account" className="text-teal-700 underline underline-offset-4">
                Add your college
              </Link>
            </p>
          )}
        </section>
      )}

      <section className="grid gap-3 sm:grid-cols-3">
        {[
          { href: "/student/recommendations", title: "Recommended for you", text: "See how rent and travel time compare" },
          { href: "/student/preferences", title: "Your preferences", text: "Budget, commute, room type, amenities" },
          { href: "/listings", title: "Find accommodation", text: "Search reviewed listings near your college" },
          { href: "/student/saved", title: "Saved listings", text: "Places you bookmarked" },
          { href: "/messages", title: "Messages", text: "Your conversations with owners" },
          { href: "/student/roommates", title: "Roommates", text: "Find people with similar routines" },
          { href: "/student/compare", title: "Compare", text: "Rent vs commute for your shortlist" },
        ].map((card) => (
          <Link key={card.href} href={card.href} className="rounded-lg border border-slate-200 bg-white p-4 hover:border-teal-600">
            <span className="font-medium text-slate-900">{card.title}</span>
            <span className="mt-1 block text-sm text-slate-600">{card.text}</span>
          </Link>
        ))}
      </section>
    </div>
  );
}
