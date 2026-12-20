"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Suspense } from "react";
import { useAuth } from "@/lib/auth";
import { ROLE_LABELS, type Role } from "@/lib/types";

const paths = {
  home: "M3 10 12 3l9 7v10H15v-7H9v7H3Z",
  search: "M18 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0Zm-2 5 5 6",
  saved: "M6 3h12v18l-6-4-6 4Z",
  chat: "M3 4h18v13H9l-6 4Z M8 9h8m-8 4h4",
  people: "M12 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM2 21v-2a6 5 0 0 1 12 0v2M16 5a4 4 0 0 1 0 7m1 3q5 0 5 6",
  user: "M16 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM4 21a8 7 0 0 1 16 0",
  review: "M3 12l6 6L21 5",
  flag: "M5 21V4h14l-3 5 3 5H5",
  fare: "M5 4h14M5 9h14M8 4c10 0 9 10 0 10H6l8 7",
};

type Tab = [string, string, keyof typeof paths];
const tabs: Record<Role | "guest", Tab[]> = {
  guest: [["/", "Home", "home"], ["/listings", "Explore", "search"], ["/login", "Log in", "user"]],
  STUDENT: [["/student", "Home", "home"], ["/listings", "Explore", "search"],
    ["/student/saved", "Saved", "saved"], ["/student/roommates", "Roommates", "people"], ["/messages", "Inbox", "chat"]],
  OWNER: [["/owner", "My listings", "home"], ["/messages", "Inbox", "chat"], ["/account", "Account", "user"]],
  ADMIN: [["/admin", "Users", "people"], ["/admin/listings", "Review", "review"], ["/admin/reports", "Reports", "flag"],
    ["/admin/owners", "Owners", "user"], ["/admin/fares", "Fares", "fare"]],
};

function BottomTabs({ role }: { role: Role | "guest" }) {
  const path = usePathname();
  const links = tabs[role];
  const current = links.find(([url]) => url === path)
    ?? links.find(([url]) => url.split("/").length > 2 && path.startsWith(url + "/"))
    ?? links.find(([url]) => path.startsWith(url + "/"));
  return (
    <nav aria-label="Main" className="app-tabs">
      {links.map(([href, label, icon]) => (
        <Link key={href} href={href} aria-current={href === current?.[0] ? "page" : undefined}>
          <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor"
            strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <path d={paths[icon]} />
          </svg>
          {label}
        </Link>
      ))}
    </nav>
  );
}

export default function SiteHeader() {
  const { state, logout } = useAuth();
  const router = useRouter();
  const user = state.status === "authenticated" ? state.user : null;

  async function handleLogout() {
    await logout();
    router.push("/");
  }

  return (
    <>
      <header className="site-header border-b border-slate-200">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-2 px-3 py-2 text-xs sm:gap-x-4 sm:px-4 sm:text-sm font-medium text-teal-800">
          <Link href="/" className="brand mr-auto flex min-h-11 items-center gap-2 text-lg font-bold sm:text-xl tracking-tight">
            <svg aria-hidden="true" width="36" height="36" viewBox="0 0 32 32" fill="none">
              <rect width="32" height="32" rx="7" fill="var(--primary)"/>
              <path d="M6 15 16 6.5 26 15M8.5 15.5V21q0 4 4 4h7q4 0 4-4v-5.5" stroke="var(--surface)" strokeWidth="2.4" strokeLinecap="round"/>
              <path d="M14 24V16h4v8" stroke="var(--surface)" strokeWidth="2.2" fill="none" strokeLinecap="round"/>
            </svg>
            CampusNest
          </Link>
          {user?.role === "STUDENT" && <Link className="py-3" href="/student/recommendations">For you</Link>}
          {user && (
            <>
              <Link href="/account" className="flex min-h-11 items-center gap-2" title={user.displayName}>
                <span className="hidden sm:inline">{user.displayName} · {ROLE_LABELS[user.role]} · </span>Account
              </Link>
              <button type="button" onClick={handleLogout} className="text-slate-600">Log out</button>
            </>
          )}
          {state.status === "anonymous" && <Link href="/login" className="hidden px-3 py-3 text-slate-800 sm:block">Log in</Link>}
          {state.status === "anonymous" && <Link href="/register" className="rounded-lg bg-teal-700 px-5 py-3 text-white">Sign up</Link>}
        </div>
      </header>
      <Suspense fallback={null}><BottomTabs role={user?.role ?? "guest"} /></Suspense>
    </>
  );
}
