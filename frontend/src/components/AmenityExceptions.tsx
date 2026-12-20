import { TextField } from "./form";

export function ExceptionsField({ value, onChange, error }: {
  value: string;
  onChange: (value: string) => void;
  error?: string;
}) {
  return (
    <TextField label="Amenities Exceptions / Not Available" value={value} onChange={onChange}
      placeholder="No AC, No parking, No elevator" maxLength={300} error={error}
      hint="Optional. Separate items with commas. Keep your amenities checklist consistent." />
  );
}

export function ExceptionBadges({ value }: { value: string | null }) {
  const items = new Set(value?.split(/[,;\n]/).map((item) => item.trim()).filter(Boolean));
  if (!items.size) return null;
  return (
    <span className="my-2 flex flex-wrap gap-1.5">
      {Array.from(items, (item) => (
        <span key={item} className="rounded-xl bg-amber-50 px-2.5 py-1 text-xs font-semibold text-amber-900 ring-1 ring-inset ring-amber-200 [overflow-wrap:anywhere]">
          <span aria-hidden="true">⚠ </span><span className="sr-only">Unavailable </span>{item}
        </span>
      ))}
    </span>
  );
}
