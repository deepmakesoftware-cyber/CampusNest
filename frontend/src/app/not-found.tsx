import { SearchX } from "lucide-react";
import Link from "next/link";

export default function NotFound() {
  return (
    <main className="mx-auto flex w-full max-w-form flex-1 flex-col items-center justify-center page-x py-20 text-center">
      <span className="flex h-16 w-16 items-center justify-center rounded-2xl bg-brand-50 text-brand-700">
        <SearchX className="h-8 w-8" aria-hidden="true" />
      </span>
      <h1 className="mt-6 text-3xl font-bold text-stone-900">We couldn&apos;t find that page</h1>
      <p className="mt-3 text-stone-600">The link may be old, or the page may have moved.</p>
      <div className="mt-8 flex flex-wrap justify-center gap-3">
        <Link href="/" className="rounded-lg bg-brand-700 px-5 py-2.5 font-semibold text-white hover:bg-brand-800">Go to the homepage</Link>
        <Link href="/listings" className="rounded-lg border border-stone-300 bg-surface px-5 py-2.5 font-semibold text-stone-800 hover:bg-stone-50">Find accommodation</Link>
      </div>
    </main>
  );
}
