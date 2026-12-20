import Link from "next/link";

const levels = {
  HIGH: { label: "High", color: "bg-rose-50 text-rose-800" },
  MEDIUM: { label: "Medium", color: "bg-amber-50 text-amber-900" },
  LOW: { label: "Low", color: "bg-teal-50 text-teal-800" },
  UNKNOWN: { label: "Needs input", color: "bg-slate-100 text-slate-700" },
};

export type Conflict = {
  key: string;
  topic: string;
  severity: keyof typeof levels;
  reason: string;
  rule: string;
};

type Props = {
  conflicts: Conflict[];
  rules: string[];
  frozen: boolean;
  busy: boolean;
  onChange: (key: string, include: boolean) => void;
};

export default function ConflictSimulator({ conflicts, rules, frozen, busy, onChange }: Props) {
  const order = Object.keys(levels);
  const ranked = [...conflicts].sort((a, b) => order.indexOf(a.severity) - order.indexOf(b.severity));
  return (
    <details className="rounded-2xl border border-teal-900/10 bg-white p-4 print:hidden">
      <summary className="cursor-pointer py-2 font-semibold text-teal-900">
        Conflict simulator · {conflicts.filter((item) => item.severity === "HIGH").length} high
        {" · "}{conflicts.filter((item) => item.severity === "MEDIUM").length} medium
      </summary>
      <p className="my-3 text-sm text-slate-600">
        These estimates compare the largest differences in current household preferences. They cannot predict how people will behave.
        {" "}{frozen ? "This agreement already has signatures. Suggestions are read-only." : "Any roommate can add or remove a suggested rule until someone signs."}
      </p>
      <Link href="/student/roommates/profile" className="text-sm font-medium text-teal-800 underline">Update household preferences</Link>
      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        {ranked.map((item) => {
          const included = rules.includes(item.key);
          const level = levels[item.severity];
          return (
            <section key={item.key} className="flex flex-col gap-3 rounded-2xl border border-slate-200 p-4 text-sm">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="font-semibold">{item.topic}</h3>
                <span className={"rounded-full px-2.5 py-1 text-xs font-semibold " + level.color}>{level.label}</span>
              </div>
              <p className="text-slate-600">{item.reason}</p>
              <p className="rounded-xl bg-slate-50 p-3"><strong className="mb-1 block text-xs text-teal-800">Suggested compromise</strong>{item.rule}</p>
              {frozen ? included && <span className="text-teal-800">Included in agreement</span> : (
                <button type="button" className="mt-auto rounded-xl border border-teal-700 px-2 font-semibold text-teal-800 aria-pressed:bg-teal-50 disabled:opacity-60"
                  disabled={busy} aria-pressed={included} onClick={() => onChange(item.key, !included)}>
                  {included ? "✓ Added · Remove rule" : "+ Add to agreement"}
                </button>
              )}
            </section>
          );
        })}
      </div>
    </details>
  );
}
