"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";

/**
 * B6: Hindi and Marathi. A dictionary translation layer: after React has put a page on the screen, known
 * English interface text is replaced by the chosen language (lib/i18n/hi.json, mr.json). Keys are the English
 * text exactly as shown; "{0}" in a key matches any value ("· {0} km away"). Text React has not taken over yet
 * (still hydrating) is left alone, so React and the translation never disagree. People's own words (listing
 * titles, messages) are not in the dictionaries, so they are shown as written. Unknown text stays English.
 */

export type Lang = "en" | "hi" | "mr";
export const LANGS: { code: Lang; name: string }[] = [
  { code: "en", name: "English" },
  { code: "hi", name: "हिन्दी" },
  { code: "mr", name: "मराठी" },
];
const STORAGE_KEY = "campusnest.lang";
const ATTRS = ["placeholder", "aria-label", "title", "alt"];
const SKIP = "script, style, code, pre, textarea, [translate='no']";
type Dict = Record<string, string>;

const LangContext = createContext<{ lang: Lang; setLang: (l: Lang) => void }>({ lang: "en", setLang: () => {} });
export const useLang = () => useContext(LangContext);

/** React marks the DOM it manages; only that text is translated (see the class comment). */
function reactOwns(node: Node): boolean {
  const el = node.nodeType === Node.TEXT_NODE ? node.parentElement : (node as Element);
  return !!el && (Object.keys(node).some((k) => k.startsWith("__reactFiber$")) || Object.keys(el).some((k) => k.startsWith("__reactFiber$")));
}

class DomTranslator {
  private exact: Dict = {};
  private patterns: { re: RegExp; out: string }[] = [];
  private enabled = false;
  private readonly original = new WeakMap<Node, string>();
  private readonly written = new WeakMap<Node, string>();
  private readonly attrs = new WeakMap<Element, Record<string, { original: string; written: string }>>();

  use(dict: Dict | null) {
    this.enabled = dict !== null;
    this.exact = {};
    this.patterns = [];
    for (const [en, tr] of Object.entries(dict ?? {})) {
      if (/\{\d+\}/.test(en)) {
        const re = "^" + en.split(/\{\d+\}/).map((part) => part.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")).join("(.+?)") + "$";
        this.patterns.push({ re: new RegExp(re), out: tr });
      } else {
        this.exact[en] = tr;
      }
    }
  }

  /** The translation of a piece of text, keeping its surrounding spaces; null if there is none. */
  private translate(text: string): string | null {
    const core = text.replace(/\s+/g, " ").trim();
    if (!core) return null;
    const lead = /^\s/.test(text) ? " " : "";
    const trail = /\s$/.test(text) ? " " : "";
    const hit = this.exact[core] ?? this.byPattern(core);
    return hit === null || hit === undefined ? null : lead + hit + trail;
  }

  private byPattern(core: string): string | null {
    for (const p of this.patterns) {
      const m = core.match(p.re);
      if (m) return p.out.replace(/\{(\d+)\}/g, (_, i) => this.exact[m[Number(i) + 1]] ?? m[Number(i) + 1]);
    }
    return null;
  }

  private skipped(el: Element | null) {
    return !el || !!el.closest(SKIP);
  }

  text(node: Text) {
    if (this.skipped(node.parentElement) || !reactOwns(node)) return;
    const now = node.nodeValue ?? "";
    if (this.written.get(node) !== now) this.original.set(node, now); // React (re)wrote it: new English
    const english = this.original.get(node) ?? now;
    const want = this.enabled ? this.translate(english) ?? english : english;
    if (want !== now) {
      node.nodeValue = want;
    }
    this.written.set(node, want);
  }

  attributes(el: Element) {
    if (this.skipped(el) || !reactOwns(el)) return;
    let seen = this.attrs.get(el);
    for (const name of ATTRS) {
      const now = el.getAttribute(name);
      if (now === null) continue;
      seen ??= {};
      const entry = seen[name];
      const english = entry && entry.written === now ? entry.original : now;
      const want = this.enabled ? this.translate(english) ?? english : english;
      if (want !== now) el.setAttribute(name, want);
      seen[name] = { original: english, written: want };
    }
    if (seen) this.attrs.set(el, seen);
  }

  scan(root: Node) {
    if (root.nodeType === Node.TEXT_NODE) return this.text(root as Text);
    if (root.nodeType !== Node.ELEMENT_NODE) return;
    this.attributes(root as Element);
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT);
    for (let n = walker.nextNode(); n; n = walker.nextNode()) {
      if (n.nodeType === Node.TEXT_NODE) this.text(n as Text);
      else this.attributes(n as Element);
    }
  }
}

export function TranslationProvider({ children }: { children: ReactNode }) {
  const [lang, setLangState] = useState<Lang>("en");
  const translator = useRef<DomTranslator | null>(null);

  const setLang = useCallback((l: Lang) => {
    setLangState(l);
    try {
      localStorage.setItem(STORAGE_KEY, l);
    } catch {
      /* private window: the choice lasts for this visit only */
    }
  }, []);

  // The saved choice is read after the first render, so the server and the browser start out the same.
  useEffect(() => {
    let saved: string | null = null;
    try {
      saved = localStorage.getItem(STORAGE_KEY);
    } catch {
      /* ignore */
    }
    if (saved === "hi" || saved === "mr") queueMicrotask(() => setLangState(saved as Lang));
  }, []);

  // Load the dictionary, translate the page, and keep translating whatever React changes.
  useEffect(() => {
    const t = (translator.current ??= new DomTranslator());
    let cancelled = false;
    document.documentElement.lang = lang;
    const load: Promise<Dict | null> = lang === "hi" ? import("@/lib/i18n/hi.json").then((m) => m.default as Dict)
      : lang === "mr" ? import("@/lib/i18n/mr.json").then((m) => m.default as Dict)
      : Promise.resolve(null);
    const observer = new MutationObserver((mutations) => {
      for (const m of mutations) {
        if (m.type === "characterData") t.text(m.target as Text);
        else if (m.type === "attributes") t.attributes(m.target as Element);
        else m.addedNodes.forEach((n) => t.scan(n));
      }
    });
    const timers: number[] = [];
    load.then((dict) => {
      if (cancelled) return;
      t.use(dict);
      t.scan(document.body);
      observer.observe(document.body, { subtree: true, childList: true, characterData: true, attributes: true, attributeFilter: ATTRS });
      // Parts of the page that finish hydrating later are picked up by a few re-scans.
      for (const ms of [300, 1000, 2500]) timers.push(window.setTimeout(() => t.scan(document.body), ms));
    });
    return () => {
      cancelled = true;
      observer.disconnect();
      timers.forEach((id) => window.clearTimeout(id));
    };
  }, [lang]);

  const value = useMemo(() => ({ lang, setLang }), [lang, setLang]);
  return <LangContext.Provider value={value}>{children}</LangContext.Provider>;
}

/** The language menu in the header. Its own option names are never translated. */
export function LanguageSwitcher() {
  const { lang, setLang } = useLang();
  return (
    <label className="flex items-center">
      <span className="sr-only">Language</span>
      <select translate="no" value={lang} onChange={(e) => setLang(e.target.value as Lang)}
        className="rounded-md border border-stone-300 bg-surface px-2 py-1.5 text-sm text-stone-800">
        {LANGS.map((l) => <option key={l.code} value={l.code}>{l.name}</option>)}
      </select>
    </label>
  );
}
