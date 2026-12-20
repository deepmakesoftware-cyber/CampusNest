import { BadgeCheck, Bus, Scale, Sparkles, Users } from "lucide-react";
import HomeActions from "./HomeActions";

const FEATURES = [
  { icon: Sparkles, title: "An explained score", text: "Every listing is scored out of 100 for your budget, commute, room type, amenities and trust, with the reason for each part." },
  { icon: Bus, title: "Rent vs commute", text: "Compare up to six places by rent, bills and the estimated time and cost of getting to college." },
  { icon: Users, title: "Compatible roommates", text: "Match on sleep, study and cleanliness habits. Contact details are shared only when both of you agree." },
  { icon: BadgeCheck, title: "Checked listings", text: "An administrator reviews every listing before students see it, and owner identity checks are shown." },
];

const STEPS = [
  { title: "Tell us what you need", text: "Your college, budget, longest commute and must-have amenities." },
  { title: "See places ranked for you", text: "Open any listing to see exactly why it scored the way it did." },
  { title: "Compare, enquire, move in", text: "Shortlist, compare total monthly cost, and message owners privately." },
];

// An illustration of what a recommendation looks like. The numbers are an example, not a real listing.
const EXAMPLE_PARTS = [
  { label: "Budget", weight: 30, score: 92 },
  { label: "Commute", weight: 25, score: 100 },
  { label: "Room type", weight: 15, score: 100 },
  { label: "Amenities", weight: 15, score: 85 },
  { label: "Trust", weight: 15, score: 80 },
];

export default function Home() {
  return (
    <main className="w-full">
      <section className="border-b border-stone-200 bg-gradient-to-br from-brand-50 via-surface to-amber-50">
        <div className="mx-auto grid w-full max-w-page items-center gap-12 page-x py-16 lg:grid-cols-[1.1fr_1fr] lg:py-24">
          <div>
            <p className="inline-flex items-center gap-2 rounded-full bg-surface px-3 py-1 text-sm font-medium text-brand-800 shadow-sm ring-1 ring-brand-100">
              For students in Mumbai · starting with VJTI
            </p>
            <h1 className="mt-5 text-4xl font-bold tracking-tight text-stone-900 lg:text-5xl 2xl:text-6xl">
              Find a place to live that fits your budget, commute and lifestyle.
            </h1>
            <p className="mt-5 max-w-2xl text-lg text-stone-600">
              CampusNest ranks accommodation near your college, explains every score, compares rent and bills against
              travel time, and helps you find a compatible roommate.
            </p>
            <div className="mt-8">
              <HomeActions />
            </div>
          </div>

          <div className="rounded-2xl border border-stone-200 bg-surface p-6 shadow-xl shadow-brand-900/5">
            <div className="flex items-start justify-between gap-4">
              <div>
                <p className="text-sm text-stone-500">Example recommendation</p>
                <p className="mt-1 text-xl font-semibold text-stone-900">A double room near your college</p>
                <p className="text-stone-600">₹9,500 rent · ₹800 bills · 8 min walk</p>
              </div>
              <span className="pop-in flex h-16 w-16 flex-none items-center justify-center rounded-full bg-brand-700 text-2xl font-bold text-white">94</span>
            </div>
            <ul className="mt-6 space-y-3">
              {EXAMPLE_PARTS.map((p) => (
                <li key={p.label}>
                  <div className="flex justify-between text-sm">
                    <span className="font-medium text-stone-800">{p.label} <span className="font-normal text-stone-500">({p.weight}%)</span></span>
                    <span className="tabular-nums text-stone-600">{p.score}/100</span>
                  </div>
                  <div className="mt-1 h-2.5 rounded-full bg-stone-100">
                    <div className="bar-fill h-2.5 rounded-full bg-brand-600" style={{ width: `${p.score}%` }} />
                  </div>
                </li>
              ))}
            </ul>
            <p className="mt-5 flex items-center gap-2 text-sm text-stone-500">
              <Scale className="h-4 w-4" aria-hidden="true" /> Illustration of the score breakdown every listing gets.
            </p>
          </div>
        </div>
      </section>

      <section className="mx-auto w-full max-w-page page-x py-16">
        <h2 className="text-2xl font-semibold text-stone-900">Everything you need to choose, in one place</h2>
        <div className="mt-8 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {FEATURES.map(({ icon: Icon, title, text }) => (
            <div key={title} className="card-hover rounded-xl border border-stone-200 bg-surface p-6">
              <span className="flex h-12 w-12 items-center justify-center rounded-xl bg-brand-50 text-brand-700">
                <Icon className="h-6 w-6" aria-hidden="true" />
              </span>
              <h3 className="mt-4 text-lg font-semibold text-stone-900">{title}</h3>
              <p className="mt-2 text-stone-600">{text}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="border-t border-stone-200 bg-surface">
        <div className="mx-auto w-full max-w-page page-x py-16">
          <h2 className="text-2xl font-semibold text-stone-900">How it works</h2>
          <ol className="mt-8 grid gap-6 md:grid-cols-3">
            {STEPS.map((s, i) => (
              <li key={s.title} className="flex gap-4">
                <span className="flex h-10 w-10 flex-none items-center justify-center rounded-full bg-brand-700 font-semibold text-white">{i + 1}</span>
                <div>
                  <h3 className="text-lg font-semibold text-stone-900">{s.title}</h3>
                  <p className="mt-1 text-stone-600">{s.text}</p>
                </div>
              </li>
            ))}
          </ol>
        </div>
      </section>
    </main>
  );
}
