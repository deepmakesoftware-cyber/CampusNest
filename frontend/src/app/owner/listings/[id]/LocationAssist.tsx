"use client";

import { Crosshair, MapPin, Search, Wand2 } from "lucide-react";
import { useEffect, useState } from "react";
import LocationMap from "@/components/LocationMap";
import { api, errorMessage } from "@/lib/api";
import { distanceKm, formatKm } from "@/lib/geo";
import type { College, NearbyStation, Place } from "@/lib/types";

type Props = {
  latitude: number | null;
  longitude: number | null;
  addressLine: string;
  locality: string;
  pincode: string;
  /** Moves the pin. */
  setPoint: (latitude: number, longitude: number) => void;
  /** Copies the place's address into the form: only into empty fields, or into all of them when overwrite is true. */
  fill: (place: Place, overwrite: boolean) => void;
};

type Status = { kind: "idle" } | { kind: "busy"; text: string } | { kind: "info" | "error"; text: string };

const same = (a: string | null, b: string) => (a ?? "").trim().toLowerCase() === b.trim().toLowerCase();

/**
 * B8 + "auto-fill from location": three ways to place the pin (address search, current location,
 * clicking the map), and whenever the pin moves the address, locality and PIN code are filled in
 * from OpenStreetMap. Fields the owner already typed are never overwritten without asking.
 */
export default function LocationAssist({ latitude, longitude, addressLine, locality, pincode, setPoint, fill }: Props) {
  const [query, setQuery] = useState("");
  const [results, setResults] = useState<Place[] | null>(null);
  const [mapPlace, setMapPlace] = useState<Place | null>(null);
  const [status, setStatus] = useState<Status>({ kind: "idle" });
  const [colleges, setColleges] = useState<College[]>([]);
  const [stations, setStations] = useState<{ key: string; list: NearbyStation[] } | null>(null);

  useEffect(() => {
    api<College[]>("/api/v1/colleges").then(setColleges).catch(() => setColleges([]));
  }, []);

  // B22: nearest railway stations for the pin (from the B9 station list; no internet needed).
  const pinKey = latitude !== null && longitude !== null ? `${latitude},${longitude}` : null;
  useEffect(() => {
    if (!pinKey) return;
    let stale = false;
    api<NearbyStation[]>(`/api/v1/rail/nearest?lat=${latitude}&lng=${longitude}`)
      .then((list) => { if (!stale) setStations({ key: pinKey, list }); })
      .catch(() => { if (!stale) setStations(null); });
    return () => { stale = true; };
  }, [pinKey, latitude, longitude]);
  const nearStations = stations && stations.key === pinKey ? stations.list : [];

  async function lookup(lat: number, lng: number) {
    setStatus({ kind: "busy", text: "Finding the address at the pin…" });
    try {
      const place = await api<Place | undefined>(`/api/v1/geo/reverse?lat=${lat}&lng=${lng}`);
      if (!place) {
        setMapPlace(null);
        setStatus({ kind: "info", text: "The map has no address for this spot. Please type it in." });
        return;
      }
      setMapPlace(place);
      fill(place, false);
      setStatus({ kind: "info", text: "Address filled in from the map pin. Please check it." });
    } catch (e) {
      setStatus({ kind: "error", text: errorMessage(e) });
    }
  }

  function pickOnMap(lat: number, lng: number) {
    setPoint(lat, lng);
    void lookup(lat, lng);
  }

  // Not a <form>: this sits inside the listing form, and a nested form would submit (save) the listing.
  async function search() {
    if (query.trim().length < 3) {
      setStatus({ kind: "error", text: "Type at least 3 characters of the address." });
      return;
    }
    setStatus({ kind: "busy", text: "Searching…" });
    setResults(null);
    try {
      const found = await api<Place[]>(`/api/v1/geo/search?q=${encodeURIComponent(query.trim())}`);
      setResults(found);
      setStatus(found.length ? { kind: "idle" } : { kind: "info", text: "Nothing found in the Mumbai area. Try the building or road name, or click the map." });
    } catch (e) {
      setStatus({ kind: "error", text: errorMessage(e) });
    }
  }

  function choose(place: Place) {
    setPoint(place.latitude, place.longitude);
    setMapPlace(place);
    fill(place, false);
    setResults(null);
    setStatus({ kind: "info", text: "Pin placed and address filled in. Move the pin if the building is slightly off." });
  }

  function useCurrentLocation() {
    if (!("geolocation" in navigator)) {
      setStatus({ kind: "error", text: "This browser cannot share its location. Search for the address or click the map." });
      return;
    }
    setStatus({ kind: "busy", text: "Asking your browser for your location…" });
    navigator.geolocation.getCurrentPosition(
      (pos) => pickOnMap(Math.round(pos.coords.latitude * 1e6) / 1e6, Math.round(pos.coords.longitude * 1e6) / 1e6),
      (err) =>
        setStatus({
          kind: "error",
          text: err.code === err.PERMISSION_DENIED
            ? "Location permission was refused. You can allow it in the browser, or search for the address instead."
            : "Your location could not be found. Search for the address or click the map.",
        }),
      { enableHighAccuracy: true, timeout: 15000 },
    );
  }

  // The map's address differs from what the owner typed: offer to use it, never overwrite silently.
  const differs = mapPlace && (
    (mapPlace.addressLine && addressLine.trim() && !same(mapPlace.addressLine, addressLine)) ||
    (mapPlace.locality && locality.trim() && !same(mapPlace.locality, locality)) ||
    (mapPlace.pincode && pincode.trim() && !same(mapPlace.pincode, pincode))
  );

  const nearest = latitude !== null && longitude !== null
    ? colleges
        .map((c) => ({ college: c, km: distanceKm(latitude, longitude, c.latitude, c.longitude) }))
        .sort((a, b) => a.km - b.km)
        .slice(0, 4)
    : [];

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-end gap-2" role="search">
        <label className="min-w-0 flex-1">
          <span className="text-sm font-medium text-stone-800">Find the address</span>
          <input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter") {
                e.preventDefault();
                void search();
              }
            }}
            maxLength={200}
            placeholder="Building, road or area, e.g. Shiv Sadan, Bhau Daji Road"
            className="mt-1 block w-full rounded-md border border-stone-300 bg-surface px-3 py-2 text-stone-900 focus:border-brand-600 focus:outline-none focus:ring-2 focus:ring-brand-600/30"
          />
        </label>
        <button type="button" onClick={() => void search()} className="inline-flex items-center gap-1.5 rounded-md bg-brand-700 px-4 py-2 font-medium text-white hover:bg-brand-800">
          <Search className="size-4" aria-hidden="true" /> Search
        </button>
        <button type="button" onClick={useCurrentLocation} className="inline-flex items-center gap-1.5 rounded-md border border-stone-300 bg-surface px-4 py-2 font-medium text-stone-800 hover:bg-stone-50">
          <Crosshair className="size-4" aria-hidden="true" /> Use my current location
        </button>
      </div>

      {results && results.length > 0 && (
        <ul className="divide-y divide-stone-200 rounded-md border border-stone-200 bg-surface" aria-label="Search results">
          {results.map((p) => (
            <li key={`${p.latitude},${p.longitude}`}>
              <button type="button" onClick={() => choose(p)} className="flex w-full items-start gap-2 px-3 py-2 text-left hover:bg-brand-50">
                <MapPin className="mt-1 size-4 flex-none text-brand-700" aria-hidden="true" />
                <span className="text-sm text-stone-800">{p.label ?? `${p.latitude}, ${p.longitude}`}</span>
              </button>
            </li>
          ))}
        </ul>
      )}

      {status.kind !== "idle" && (
        <p role="status" className={`text-sm ${status.kind === "error" ? "text-red-700" : "text-stone-600"}`}>{status.text}</p>
      )}

      {differs && mapPlace && (
        <div className="rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900">
          <p>
            The map says: <strong>{[mapPlace.addressLine, mapPlace.locality, mapPlace.pincode].filter(Boolean).join(" · ")}</strong>.
            That is different from what you typed.
          </p>
          <button type="button" onClick={() => fill(mapPlace, true)} className="mt-1 inline-flex items-center gap-1 font-medium text-amber-900 underline underline-offset-4">
            <Wand2 className="size-4" aria-hidden="true" /> Use the map&apos;s address
          </button>
        </div>
      )}

      <LocationMap latitude={latitude} longitude={longitude} onChange={pickOnMap} label="Map. Click to set the property location." />

      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-stone-500">
        <span>Address search and map data © OpenStreetMap contributors.</span>
        {latitude !== null && longitude !== null && (
          <button type="button" onClick={() => void lookup(latitude, longitude)} className="inline-flex items-center gap-1 font-medium text-brand-700 underline underline-offset-4">
            <Wand2 className="size-3.5" aria-hidden="true" /> Fill in the address from the pin
          </button>
        )}
      </div>

      {(nearest.length > 0 || nearStations.length > 0) && (
        <div className="space-y-2 rounded-md border border-stone-200 bg-stone-50 px-3 py-2">
          {nearest.length > 0 && <p className="text-sm font-medium text-stone-800">Distance to colleges (straight line, filled in automatically)</p>}
          <ul className="mt-1 flex flex-wrap gap-x-5 gap-y-1 text-sm text-stone-700">
            {nearest.map(({ college, km }) => (
              <li key={college.id}>
                {college.shortName} <span className="tabular-nums text-stone-500">{formatKm(km)}</span>
              </li>
            ))}
          </ul>
          {nearStations.length > 0 && (
            <>
              <p className="text-sm font-medium text-stone-800">Nearest railway stations (filled in automatically)</p>
              <ul className="flex flex-wrap gap-x-5 gap-y-1 text-sm text-stone-700">
                {nearStations.map((st) => (
                  <li key={st.name}>
                    {st.name} <span className="text-stone-500">· {st.walkMinutes} min walk · {st.lines.join(", ")}</span>
                  </li>
                ))}
              </ul>
            </>
          )}
        </div>
      )}
    </div>
  );
}
