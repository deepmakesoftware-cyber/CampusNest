"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useSyncExternalStore } from "react";
import {
  BadgeCheck, Building2, Flag, HandHelping, Home, Mail, LayoutDashboard, LogOut, MessageSquare, Search, Sparkles, Star,
  TrainFront, UserRound, Users, Wallet, type LucideIcon,
} from "lucide-react";
import { LanguageSwitcher } from "@/components/Translator";
import { useAuth } from "@/lib/auth";
import { ROLE_LABELS, type Role } from "@/lib/types";

// True once this component has hydrated. The header sits in its own Suspense boundary, which can
// hydrate after the login check has finished; until then it must draw what the server drew
// (the "loading" header), or React reports a hydration mismatch.
const noSubscribe = () => () => {};
function useHydrated() {
  return useSyncExternalStore(noSubscribe, () => true, () => false);
}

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
    { href: "/admin/listings", label: "Review", icon: BadgeCheck },
    { href: "/admin/reports", label: "Reports", icon: Flag },
    { href: "/admin/owners", label: "Owners", icon: UserRound },
    { href: "/admin/assisted", label: "For owners", icon: HandHelping },
    { href: "/admin", label: "Users", icon: Users, exact: true },
    { href: "/admin/fares", label: "Fares", icon: Wallet },
    { href: "/admin/rail", label: "Trains", icon: TrainFront },
    { href: "/admin/outbox", label: "Emails", icon: Mail },
  ],
};

function isActive(pathname: string, item: NavItem) {
  return item.exact ? pathname === item.href : pathname === item.href || pathname.startsWith(`${item.href}/`);
}

export default function SiteHeader() {
  const { state: authState, logout } = useAuth();
  const hydrated = useHydrated();
  const state = hydrated ? authState : ({ status: "loading" } as const);
  const router = useRouter();
  const pathname = usePathname();

  async function handleLogout() {
    await logout();
    router.push("/");
  }

  const role = state.status === "authenticated" ? state.user.role : null;
  const items = NAV[role ?? "ANON"];

  return (
    <header className="sticky top-0 z-30 border-b border-stone-200 bg-surface/95 backdrop-blur print:hidden">
      <div className="mx-auto flex w-full max-w-page flex-wrap items-center justify-between gap-x-2 gap-y-2 page-x sm:gap-x-5 py-3 xl:h-16 xl:flex-nowrap xl:py-0">
        <Link href="/" className="flex items-center gap-2 whitespace-nowrap text-lg font-bold text-brand-800 sm:text-xl">
          <span className="flex size-8 items-center justify-center rounded-lg bg-brand-700 text-white sm:size-9">
            <Home className="h-5 w-5" aria-hidden="true" />
          </span>
          CampusNest
        </Link>

        <nav aria-label="Main" className="order-last -mx-1 flex w-full items-center gap-0.5 overflow-x-auto pb-1 xl:order-none xl:mx-0 xl:w-auto xl:flex-1 xl:justify-center xl:overflow-visible xl:pb-0">
          {items.map((item) => {
            const active = isActive(pathname, item);
            const Icon = item.icon;
            return (
              <Link
                key={item.href}
                href={item.href}
                aria-current={active ? "page" : undefined}
                className={`flex items-center gap-1.5 whitespace-nowrap rounded-lg px-2 py-2 text-sm font-medium 2xl:gap-2 2xl:px-2.5 ${
                  active ? "bg-brand-50 text-brand-800" : "text-stone-700 hover:bg-stone-100 hover:text-stone-900"
                }`}
              >
                <Icon className="size-5" aria-hidden="true" />
                {item.label}
              </Link>
            );
          })}
        </nav>

        <div className="flex items-center gap-1 sm:gap-2">
          <LanguageSwitcher />
          {state.status === "anonymous" && (
            <>
              <Link href="/login" className="whitespace-nowrap rounded-lg px-2.5 py-2 text-sm font-medium text-stone-700 hover:bg-stone-100 sm:px-3">Log in</Link>
              <Link href="/register" className="whitespace-nowrap rounded-lg bg-brand-700 px-3 py-2 text-sm font-semibold text-white hover:bg-brand-800 sm:px-4">Sign up</Link>
            </>
          )}
          {state.status === "authenticated" && (
            <>
              <Link
                href="/account"
                aria-current={pathname === "/account" ? "page" : undefined}
                className="flex items-center gap-2 rounded-lg px-2 py-1.5 hover:bg-stone-100"
                title="Your account"
              >
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-brand-100 text-sm font-semibold text-brand-800" aria-hidden="true">
                  {state.user.displayName.trim().charAt(0).toUpperCase()}
                </span>
                <span className="hidden text-left leading-tight 2xl:block">
                  <span className="block max-w-40 truncate text-sm font-medium text-stone-900">{state.user.displayName}</span>
                  <span className="block text-xs text-stone-500">{ROLE_LABELS[state.user.role]} · Account</span>
                </span>
              </Link>
              <button
                type="button"
                onClick={handleLogout}
                title="Log out"
                className="flex items-center gap-1.5 whitespace-nowrap rounded-lg px-3 py-2 text-sm font-medium text-stone-700 hover:bg-stone-100"
              >
                <LogOut className="size-5" aria-hidden="true" />
                <span className="sr-only 2xl:not-sr-only">Log out</span>
              </button>
            </>
          )}
        </div>
      </div>
    </header>
  );
}
