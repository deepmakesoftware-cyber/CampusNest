import type { Metadata } from "next";
import ListingSearch from "./ListingSearch";

export const metadata: Metadata = {
  title: "Find accommodation",
};

export default function ListingsPage() {
  return (
    <main className="mx-auto w-full max-w-6xl px-4 py-8">
      <p className="eyebrow mb-2">Mumbai</p>
      <h1 className="text-2xl font-semibold text-slate-900">Rooms, PGs and shared flats</h1>
      <p className="mt-1 text-slate-600">Distances are measured in a straight line from the college you choose.</p>
      <ListingSearch />
    </main>
  );
}
