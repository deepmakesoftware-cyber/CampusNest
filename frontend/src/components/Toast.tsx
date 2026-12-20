"use client";

import { useSyncExternalStore } from "react";

// Short pop-up confirmations ("Saved", "Added to compare") shown at the bottom of the screen.
// Call toast() from anywhere in the browser; <Toaster /> in the root layout shows them,
// so a toast survives a page change (e.g. "Saved" before redirecting home).

type ToastKind = "success" | "info" | "error";
type ToastItem = { id: number; text: string; kind: ToastKind };

const SHOW_MS = 3000;
let items: ToastItem[] = [];
let nextId = 1;
const listeners = new Set<() => void>();

function emit() {
  listeners.forEach((l) => l());
}

export function toast(text: string, kind: ToastKind = "success") {
  const id = nextId++;
  items = [...items.slice(-2), { id, text, kind }]; // at most 3 on screen
  emit();
  window.setTimeout(() => dismiss(id), SHOW_MS);
}

function dismiss(id: number) {
  items = items.filter((t) => t.id !== id);
  emit();
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

const EMPTY: ToastItem[] = [];

const KIND_CLASSES: Record<ToastKind, string> = {
  success: "border-brand-200 bg-surface text-stone-900",
  info: "border-stone-200 bg-surface text-stone-900",
  error: "border-red-200 bg-red-50 text-red-900",
};
const KIND_ICON: Record<ToastKind, string> = { success: "✓", info: "i", error: "!" };
const ICON_CLASSES: Record<ToastKind, string> = {
  success: "bg-brand-600 text-white",
  info: "bg-stone-600 text-white",
  error: "bg-red-600 text-white",
};

export function Toaster() {
  const shown = useSyncExternalStore(subscribe, () => items, () => EMPTY);
  return (
    <div role="status" aria-live="polite" className="pointer-events-none fixed inset-x-0 bottom-24 z-30 flex flex-col items-center gap-2 px-4 sm:items-end">
      {shown.map((t) => (
        <div key={t.id} className={`slide-up pointer-events-auto flex max-w-sm items-center gap-3 rounded-lg border px-4 py-3 text-sm shadow-lg ${KIND_CLASSES[t.kind]}`}>
          <span className={`inline-flex h-6 w-6 flex-none items-center justify-center rounded-full text-xs font-bold ${ICON_CLASSES[t.kind]}`} aria-hidden="true">
            {KIND_ICON[t.kind]}
          </span>
          <span>{t.text}</span>
          <button type="button" onClick={() => dismiss(t.id)} className="ml-1 text-stone-400 hover:text-stone-700" aria-label="Dismiss">
            ×
          </button>
        </div>
      ))}
    </div>
  );
}
