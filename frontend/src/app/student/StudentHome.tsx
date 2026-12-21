"use client";

import VerifyEmailBanner from "@/components/VerifyEmailBanner";
import Link from "next/link";
import { CalendarClock, MessageSquare, Scale, Search, SlidersHorizontal, Sparkles, Star, TriangleAlert, Users } from "lucide-react";
import { useEffect, useState } from "react";
import { FormMessage } from "@/components/form";
import { api, errorMessage } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { RecoveryAlert, StudentProfile } from "@/lib/types";

export default function StudentHome() {
  const { state } = useAuth();
  const [profile, setProfile] = useState<StudentProfile | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [alerts, setAlerts] = useState<RecoveryAlert[]>([]);

  useEffect(() => {
    api<StudentProfile>("/api/v1/student/profile")
      .then(setProfile)
      .catch((e) => setError(errorMessage(e)));
    api<RecoveryAlert[]>("/api/v1/student/recovery/alerts").then(setAlerts).catch(() => setAlerts([]));
  }, []);

  const name = state.status === "authenticated" ? state.user.displayName : "";

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-stone-900">Hi, {name}</h1>
        <p className="mt-1 text-stone-600">Your CampusNest student dashboard.</p>
      </div>

      <VerifyEmailBanner />

      {error && <FormMessage kind="error">{error}</FormMessage>}

      {alerts.length > 0 && (
        <Link href="/student/recovery" className="flex items-start gap-3 rounded-xl border border-amber-300 bg-amber-50 p-4 text-amber-950 hover:bg-amber-100">
          <TriangleAlert className="mt-0.5 h-5 w-5 flex-none" aria-hidden="true" />
          <span>
            <span className="block font-semibold">
              {alerts.length === 1 ? `${alerts[0].title} is ${alerts[0].kind === "FULL" ? "now full" : "no longer listed"}` : `${alerts.length} places you were considering are no longer available`}
            </span>
            <span className="text-sm">See similar places that are free now, and message several owners at once →</span>
          </span>
        </Link>
      )}

      {profile && (
        <section className="rounded-xl border border-stone-200 bg-surface p-6">
          <h2 className="text-lg font-semibold text-stone-900">Your college</h2>
          {profile.collegeName ? (
            <p className="mt-2 text-stone-700">
              {profile.collegeName}
              {profile.course && ` · ${profile.course}`}
              {profile.yearOfStudy && ` · Year ${profile.yearOfStudy}`}
            </p>
          ) : (
            <p className="mt-2 text-stone-700">
              You haven&apos;t chosen your college yet. CampusNest needs it to estimate commute times.{" "}
              <Link href="/account" className="text-brand-700 underline underline-offset-4">
                Add your college
              </Link>
            </p>
          )}
        </section>
      )}

      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {[
          { href: "/student/recommendations", title: "Recommended for you", text: "Listings ranked by suitability, with reasons", icon: Sparkles },
          { href: "/listings", title: "Find accommodation", text: "Search reviewed listings near your college", icon: Search },
          { href: "/student/compare", title: "Compare", text: "Rent, bills and commute side by side", icon: Scale },
          { href: "/student/roommates", title: "Roommates", text: "Compatible students, matched privately", icon: Users },
          { href: "/student/preferences", title: "Your preferences", text: "Budget, commute, room type, amenities", icon: SlidersHorizontal },
          { href: "/student/saved", title: "Saved listings", text: "Places you bookmarked", icon: Star },
          { href: "/messages", title: "Messages", text: "Your conversations with owners", icon: MessageSquare },
          { href: "/student/gap-stay", title: "Gap-stay planner", text: "Where to stay until your room is free", icon: CalendarClock },
        ].map(({ href, title, text, icon: Icon }) => (
          <Link key={href} href={href} className="card-hover flex gap-4 rounded-xl border border-stone-200 bg-surface p-5">
            <span className="flex h-11 w-11 flex-none items-center justify-center rounded-lg bg-brand-50 text-brand-700">
              <Icon className="h-6 w-6" aria-hidden="true" />
            </span>
            <span>
              <span className="block font-semibold text-stone-900">{title}</span>
              <span className="mt-1 block text-sm text-stone-600">{text}</span>
            </span>
          </Link>
        ))}
      </section>

      <p className="text-sm text-stone-600">
        Did a place fall through, or do you have to move out suddenly?{" "}
        <Link href="/student/recovery" className="font-medium text-brand-700 underline underline-offset-4">Plan B: find a place fast</Link>
      </p>
    </div>
  );
}
