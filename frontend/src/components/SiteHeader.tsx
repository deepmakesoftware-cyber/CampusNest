"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import {
  BadgeCheck, Building2, Flag, Home, LayoutDashboard, LogOut, MessageSquare, Search, Sparkles, Star,
  UserRound, Users, Wallet, type LucideIcon,
} from "lucide-react";
import { useAuth } from "@/lib/auth";
import { ROLE_LABELS, type Role } from "@/lib/types";

type NavItem = { href: string; label: string; icon: LucideIcon; exact?: boolean };

const NAV: Record<Role | "ANON", NavItem[]> = {
  ANON: [{ href: "/listings", label: "Find accommodation", icon: Search }],
  STUDENT: [
    { href: "/student", label: "Dashboard", icon: LayoutDashboard, exact: true },
    { href: "/listings", label: "Find accommodation", icon: Search },
    { href: "/student/recommendations", label: "Recommended", icon: Sparkles },
    { href: "/student/roommates", label: "Roommates", icon: Users },
    { href: "/student/saved", label: "Saved", icon: Star },
    { href: "/messages", label: "Messages", icon: MessageSquare },
  ],
  OWNER: [
    { href: "/owner", label: "My listings", icon: Building2 },
    { href: "/messages", label: "Messages", icon: MessageSquare },
  ],
  ADMIN: [
    { href: "/admin/listings", label: "Listing review", icon: BadgeCheck },
    { href: "/admin/reports", label: "Reports", icon: Flag },
    { href: "/admin/owners", label: "Owners", icon: UserRound },
    { href: "/admin", label: "Users", icon: Users, exact: true },
    { href: "/admin/fares", label: "Fares", icon: Wallet },
  ],
};

function isActive(pathname: string, item: NavItem) {
  return item.exact ? pathname === item.href : pathname === item.href || pathname.startsWith(`${item.href}/`);
}

export default function SiteHeader() {
  const { state, logout } = useAuth();
  const router = useRouter();
  const pathname = usePathname();

  async function handleLogout() {
    await logout();
    router.push("/");
  }

  const role = state.status === "authenticated" ? state.user.role : null;
  const items = NAV[role ?? "ANON"];

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur print:hidden">
      <div className="mx-auto flex w-full max-w-7xl flex-wrap items-center justify-between gap-x-6 gap-y-2 px-4 py-3 lg:h-16 lg:flex-nowrap lg:py-0">
        <Link href="/" className="flex items-center gap-2 text-xl font-bold text-teal-800">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-teal-700 text-white">
            <Home className="h-5 w-5" aria-hidden="true" />
          </span>
          CampusNest
        </Link>

        <nav aria-label="Main" className="flex flex-1 flex-wrap items-center gap-0.5 lg:flex-nowrap lg:justify-center">
          {items.map((item) => {
            const active = isActive(pathname, item);
            const Icon = item.icon;
            return (
              <Link
                key={item.href}
                href={item.href}
                aria-current={active ? "page" : undefined}
                className={`flex items-center gap-2 whitespace-nowrap rounded-lg px-3 py-2 text-[15px] font-medium ${
                  active ? "bg-teal-50 text-teal-800" : "text-slate-700 hover:bg-slate-100 hover:text-slate-900"
                }`}
              >
                <Icon className="h-[18px] w-[18px]" aria-hidden="true" />
                {item.label}
              </Link>
            );
          })}
        </nav>

        <div className="flex items-center gap-2">
          {state.status === "anonymous" && (
            <>
              <Link href="/login" className="rounded-lg px-3 py-2 text-[15px] font-medium text-slate-700 hover:bg-slate-100">Log in</Link>
              <Link href="/register" className="rounded-lg bg-teal-700 px-4 py-2 text-[15px] font-semibold text-white hover:bg-teal-800">Sign up</Link>
            </>
          )}
          {state.status === "authenticated" && (
            <>
              <Link
                href="/account"
                aria-current={pathname === "/account" ? "page" : undefined}
                className="flex items-center gap-2 rounded-lg px-2 py-1.5 hover:bg-slate-100"
                title="Your account"
              >
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-teal-100 text-sm font-semibold text-teal-800" aria-hidden="true">
                  {state.user.displayName.trim().charAt(0).toUpperCase()}
                </span>
                <span className="hidden text-left leading-tight 2xl:block">
                  <span className="block max-w-40 truncate text-sm font-medium text-slate-900">{state.user.displayName}</span>
                  <span className="block text-xs text-slate-500">{ROLE_LABELS[state.user.role]} · Account</span>
                </span>
              </Link>
              <button
                type="button"
                onClick={handleLogout}
                className="flex items-center gap-1.5 rounded-lg px-3 py-2 text-[15px] font-medium text-slate-700 hover:bg-slate-100"
              >
                <LogOut className="h-[18px] w-[18px]" aria-hidden="true" />
                Log out
              </button>
            </>
          )}
        </div>
      </div>
    </header>
  );
}
