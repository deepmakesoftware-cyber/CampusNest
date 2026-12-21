"use client";

import { useSearchParams } from "next/navigation";
import { FormMessage } from "@/components/form";

const MESSAGES: Record<string, string> = {
  unverified: "Google has not confirmed that email address, so we cannot use it to sign you in.",
  suspended: "This account has been suspended. Contact CampusNest support.",
  other: "This email is already linked to a different Google account. Log in with your password instead.",
  error: "Google sign-in did not finish. Please try again.",
};

/** B1: explains why a Google sign-in was refused (?google=... on the login page). */
export default function GoogleNotice() {
  const reason = useSearchParams().get("google");
  if (!reason || !MESSAGES[reason]) return null;
  return <div className="mt-6"><FormMessage kind="error">{MESSAGES[reason]}</FormMessage></div>;
}
