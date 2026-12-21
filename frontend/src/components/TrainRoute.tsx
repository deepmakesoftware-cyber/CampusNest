import { ArrowRightLeft, Clock, Footprints, TrainFront } from "lucide-react";
import type { RailJourney } from "@/lib/types";

/** B9: a local-train journey as steps: walk, wait, each train (with changes), walk. All times are estimates. */
export default function TrainRoute({ journey, destination = "college" }: { journey: RailJourney; destination?: string }) {
  return (
    <ol className="space-y-1 text-xs text-stone-600" aria-label="Train route">
      <li className="flex gap-1.5"><Footprints className="mt-0.5 size-3.5 flex-none" aria-hidden="true" />Walk {journey.walkToStationMinutes} min to {journey.fromStation}</li>
      <li className="flex gap-1.5"><Clock className="mt-0.5 size-3.5 flex-none" aria-hidden="true" />Wait about {journey.waitMinutes} min</li>
      {journey.legs.map((leg, i) => (
        <li key={i} className="space-y-1">
          {leg.changeMinutesBefore > 0 && (
            <p className="flex gap-1.5"><ArrowRightLeft className="mt-0.5 size-3.5 flex-none" aria-hidden="true" />Change at {leg.fromStation} (about {leg.changeMinutesBefore} min)</p>
          )}
          <p className="flex gap-1.5 text-stone-800">
            <TrainFront className="mt-0.5 size-3.5 flex-none text-brand-700" aria-hidden="true" />
            <span>
              <strong className="font-medium">{leg.lineName}</strong> towards {leg.towards}: {leg.fromStation} → {leg.toStation}
              {" "}({leg.stops} {leg.stops === 1 ? "stop" : "stops"}, {leg.minutes} min)
            </span>
          </p>
        </li>
      ))}
      <li className="flex gap-1.5"><Footprints className="mt-0.5 size-3.5 flex-none" aria-hidden="true" />Walk {journey.walkFromStationMinutes} min to the {destination}</li>
      <li className="text-stone-500">{journey.railKm} km by rail. Slow-train times are estimates.</li>
    </ol>
  );
}
