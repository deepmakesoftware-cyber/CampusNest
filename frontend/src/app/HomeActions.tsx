"use client";

import Link from "next/link";
import { ROLE_HOME, useAuth } from "@/lib/auth";

export default function HomeActions() {
  const { state } = useAuth();

  if (state.status === "authenticated") {
    return (
      <Link href={ROLE_HOME[state.user.role]} className="welcome-primary">
        Open dashboard
      </Link>
    );
  }
  return (
    <div className="welcome-actions">
      <Link href="/listings" className="welcome-primary">
        Find a room
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M4 12h16m-6-6 6 6-6 6" />
        </svg>
      </Link>
      <Link href="/register" className="welcome-secondary">
        Create account
      </Link>
    </div>
  );
}
