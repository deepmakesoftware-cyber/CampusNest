"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { FormMessage, SelectField, SubmitButton, TextField } from "@/components/form";
import { ApiError, api, errorMessage } from "@/lib/api";
import { formatRupees, ROOM_TYPE_LABELS } from "@/lib/listingLabels";
import type { Preferences, RoomType, TravelMode } from "@/lib/types";

type Amenity = { id: number; code: string; name: string; core: boolean };
type Wish = "must" | "nice" | "none";

const MODES: { value: TravelMode; label: string }[] = [
  { value: "ANY", label: "Whatever is practical (walk if close, otherwise auto-rickshaw)" },
  { value: "WALK", label: "Walking" },
  { value: "AUTO_RICKSHAW", label: "Auto-rickshaw" },
  { value: "LOCAL_TRAIN", label: "Local train (estimates coming soon; road estimate used for now)" },
];

const ROOM_OPTIONS = [{ value: "", label: "No choice" }].concat(
  (Object.keys(ROOM_TYPE_LABELS) as RoomType[]).map((r) => ({ value: r, label: ROOM_TYPE_LABELS[r] })),
);

// Sample Mumbai planning defaults per person, not live prices.
const estimates: Record<RoomType, { rent: number; occupants: number }> = {
  SINGLE: { rent: 15000, occupants: 1 },
  DOUBLE: { rent: 9000, occupants: 2 },
  TRIPLE: { rent: 7000, occupants: 3 },
  DORMITORY: { rent: 5000, occupants: 6 },
};

export default function PreferencesForm() {
  const router = useRouter();
  const [amenities, setAmenities] = useState<Amenity[]>([]);
  const [rent, setRent] = useState("9000");
  const [bills, setBills] = useState("1000");
  const budget = Number(rent) + Number(bills);
  const valid = /^[0-9]{1,6}$/.test(rent) && Number(rent) > 0 && /^[0-9]{1,6}$/.test(bills);
  const [commute, setCommute] = useState("40");
  const [mode, setMode] = useState<TravelMode>("ANY");
  const [rooms, setRooms] = useState<string[]>(["DOUBLE", "", ""]);
  const [wishes, setWishes] = useState<Record<string, Wish>>({});
  const [loaded, setLoaded] = useState(false);
  const [message, setMessage] = useState<{ kind: "error" | "success"; text: string } | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [pending, setPending] = useState(false);

  useEffect(() => {
    Promise.all([api<Amenity[]>("/api/v1/amenities"), api<Preferences | undefined>("/api/v1/student/preferences")])
      .then(([list, prefs]) => {
        setAmenities(list);
        if (prefs) {
          setRent(String(prefs.budgetMax - (prefs.monthlyBills ?? 0)));
          setBills(String(prefs.monthlyBills ?? 0));
          setCommute(String(prefs.maxCommuteMinutes));
          setMode(prefs.commuteMode);
          setRooms([0, 1, 2].map((i) => prefs.roomChoices[i] ?? ""));
          const w: Record<string, Wish> = {};
          prefs.mustHaveAmenities.forEach((c) => (w[c] = "must"));
          prefs.niceToHaveAmenities.forEach((c) => (w[c] = "nice"));
          setWishes(w);
        }
        setLoaded(true);
      })
      .catch((e) => setMessage({ kind: "error", text: errorMessage(e) }));
  }, []);

  const firstChoice = (rooms.find(Boolean) || "DOUBLE") as RoomType;
  function generate() {
    const { rent, occupants } = estimates[firstChoice];
    setRent(String(rent));
    setBills(String(400 + Math.round(1200 / occupants)));
    setFieldErrors((errors) => ({ ...errors, budgetMax: "" }));
  }

  async function save(event: FormEvent) {
    event.preventDefault();
    if (!valid || budget < 1000 || budget > 200000) {
      setFieldErrors({ budgetMax: "Enter whole rupees with positive rent and non-negative bills. Total must be ₹1,000–₹2,00,000." });
      return;
    }
    setPending(true);
    setMessage(null);
    setFieldErrors({});
    try {
      await api<Preferences>("/api/v1/student/preferences", {
        method: "PUT",
        json: {
          budgetMax: budget,
          monthlyBills: Number(bills),
          maxCommuteMinutes: Number(commute),
          commuteMode: mode,
          roomChoices: rooms.filter(Boolean).filter((r, i, all) => all.indexOf(r) === i),
          mustHaveAmenities: Object.keys(wishes).filter((c) => wishes[c] === "must"),
          niceToHaveAmenities: Object.keys(wishes).filter((c) => wishes[c] === "nice"),
        },
      });
      router.push("/student/recommendations");
    } catch (e) {
      setMessage({ kind: "error", text: errorMessage(e) });
      if (e instanceof ApiError) setFieldErrors(e.fields);
      setPending(false);
    }
  }

  if (!loaded && !message) return <p className="text-slate-600">Loading…</p>;

  return (
    <form onSubmit={save} className="space-y-6" noValidate>
      <div>
        <h1 className="text-2xl font-semibold text-slate-900">What are you looking for?</h1>
        <p className="mt-1 text-slate-600">CampusNest uses these answers to score and rank listings for you. You can change them any time.</p>
      </div>
      {message && <FormMessage kind={message.kind}>{message.text}</FormMessage>}

      <section className="space-y-4 rounded-lg border border-slate-200 bg-white p-5">
        <h2 className="font-semibold text-slate-900">Room type, in order of preference</h2>
        <div className="grid gap-3 sm:grid-cols-3">
          {["1st choice", "2nd choice", "3rd choice"].map((label, i) => (
            <SelectField key={label} label={label} value={rooms[i]} onChange={(v) => setRooms(rooms.map((r, j) => (j === i ? v : r)))} options={ROOM_OPTIONS} />
          ))}
        </div>
      </section>

      <section className="space-y-4 rounded-lg border border-slate-200 bg-white p-5">
        <h2 className="font-semibold text-slate-900">Budget and commute</h2>
        <div className="grid gap-3 sm:grid-cols-2">
          <TextField label="Base rent estimate (₹)" value={rent} onChange={setRent} inputMode="numeric" maxLength={6} />
          <TextField label="All bills / utilities estimate (₹)" value={bills} onChange={setBills} inputMode="numeric" maxLength={6} />
        </div>
        <div className="rounded-2xl bg-teal-900 p-4 text-white">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div aria-live="polite">
              <p className="text-sm text-teal-100">Monthly budget per person</p>
              <strong className="text-2xl">{valid ? formatRupees(budget) : "—"}</strong>
            </div>
            <button type="button" onClick={generate} className="rounded-xl bg-white px-4 py-2 text-sm font-semibold text-teal-900">Auto-Generate</button>
          </div>
          <p className="mt-3 text-xs leading-5 text-teal-100">
            Replaces both estimates using sample Mumbai rates for {ROOM_TYPE_LABELS[firstChoice]}
            {" "}({estimates[firstChoice].occupants} per room). Bills include ₹400 for electricity and water plus
            a share of ₹1,200 for Wi-Fi and maintenance. Change your first room choice above to try another estimate.
          </p>
        </div>
        <p className="text-sm text-slate-600">Recommendations use the combined total. Older budgets start with the full amount in rent and ₹0 in bills.</p>
        {fieldErrors.budgetMax && <p role="alert" className="text-sm text-red-700">{fieldErrors.budgetMax}</p>}
        <TextField label="Longest acceptable one-way commute (minutes)" value={commute} onChange={setCommute} inputMode="numeric" error={fieldErrors.maxCommuteMinutes} />
        <SelectField label="How will you usually travel?" value={mode} onChange={(v) => setMode(v as TravelMode)} options={MODES} />
      </section>

      <section className="rounded-lg border border-slate-200 bg-white p-5">
        <h2 className="font-semibold text-slate-900">Amenities</h2>
        <p className="mt-1 text-sm text-slate-600">“Must have” counts twice as much as “nice to have”.</p>
        <div className="mt-4 space-y-2">
          {amenities.map((a) => (
            <fieldset key={a.code} className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-2">
              <legend className="sr-only">{a.name}</legend>
              <span aria-hidden="true" className="text-sm text-slate-800">{a.name}</span>
              <div className="flex gap-1 text-xs">
                {(["must", "nice", "none"] as Wish[]).map((w) => {
                  const checked = (wishes[a.code] ?? "none") === w;
                  return (
                    <label key={w} className={`cursor-pointer rounded border px-2 py-1 ${checked ? "border-teal-700 bg-teal-700 text-white" : "border-slate-300 bg-white text-slate-700"}`}>
                      <input type="radio" name={`wish-${a.code}`} checked={checked} onChange={() => setWishes({ ...wishes, [a.code]: w })} className="sr-only" />
                      {w === "must" ? "Must have" : w === "nice" ? "Nice to have" : "Don't mind"}
                    </label>
                  );
                })}
              </div>
            </fieldset>
          ))}
        </div>
      </section>

      <SubmitButton pending={pending}>Save and see my recommendations</SubmitButton>
    </form>
  );
}
