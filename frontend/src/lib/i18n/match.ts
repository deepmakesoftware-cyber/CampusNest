/**
 * B6: turns a dictionary into a function that translates one piece of on-screen text (or returns null).
 * Keys are English text exactly as shown; "{0}" in a key is a blank for a changing value.
 * Pure, so scripts/i18n-check.cjs can test it.
 */
export type Dict = Record<string, string>;

/**
 * A blank only takes something that looks like a value: a number, a name, a date, or a 1–2 letter suffix
 * ("s" in "3 beds"). Not lowercase phrases, so "about {0}" never rewrites a message like "about the deposit".
 */
const valueLike = (hole: string) => hole.length <= 2 || (!/^[a-z]/.test(hole) && hole.split(" ").length <= 4);

export function buildMatcher(dict: Dict): (text: string) => string | null {
  const exact: Dict = {};
  const patterns: { re: RegExp; out: string }[] = [];
  for (const [en, tr] of Object.entries(dict)) {
    if (/\{\d+\}/.test(en)) {
      const re = "^" + en.split(/\{\d+\}/).map((part) => part.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")).join("(.+?)") + "$";
      patterns.push({ re: new RegExp(re), out: tr });
    } else {
      exact[en] = tr;
    }
  }
  const byPattern = (core: string): string | null => {
    for (const p of patterns) {
      const m = core.match(p.re);
      if (m && m.slice(1).every(valueLike)) {
        return p.out.replace(/\{(\d+)\}/g, (_, i) => exact[m[Number(i) + 1]] ?? m[Number(i) + 1]);
      }
    }
    return null;
  };
  return (text) => {
    const core = text.replace(/\s+/g, " ").trim();
    if (!core) return null;
    const hit = exact[core] ?? byPattern(core);
    return hit === null || hit === undefined ? null : (/^\s/.test(text) ? " " : "") + hit + (/\s$/.test(text) ? " " : "");
  };
}
