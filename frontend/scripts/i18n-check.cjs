/* eslint-disable @typescript-eslint/no-require-imports -- a plain Node (CommonJS) script */
// B6: checks the Hindi and Marathi dictionaries (src/lib/i18n/*.json) against the English text in the code.
// Usage: npm run i18n:check  -> lists English UI text that has no translation yet (to add to the dictionaries),
// and fails if a translation uses a {n} placeholder its English text does not have.
const ts = require("typescript");
const fs = require("fs"), path = require("path");
const root = path.join(__dirname, "..", "src");
const ATTRS = new Set(["label", "title", "hint", "placeholder", "description", "aria-label", "alt", "text", "legend", "summary", "bestLabel", "destination"]);
const out = new Map(); // text -> files
const ENT = { "&apos;": "'", "&quot;": "\"", "&amp;": "&", "&nbsp;": " ", "&lt;": "<", "&gt;": ">", "&rarr;": "→", "&larr;": "←", "&middot;": "·", "&hellip;": "…", "&ndash;": "–", "&mdash;": "—" };
const norm = (s) => s.replace(/&[a-z]+;/g, (e) => ENT[e] ?? e).replace(/\s+/g, " ").trim();
const looksLikeUi = (s) => /[A-Za-z]{2}/.test(s) && !/^[A-Z0-9_]+$/.test(s) && !s.startsWith("/") && !s.startsWith("http")
  && !/^[a-z0-9-]+(:[a-z0-9-]+)*(\s+[!a-z0-9:\[\]\/._%#-]+)*$/.test(s) // tailwind classes, ids, keys
  && !/^(use client|use server)$/.test(s) && !/[<>]/.test(s) && !/\{(?!\d+\})/.test(s) && !/^\.?[a-z]+\.[a-z]+$/.test(s) && !/^[a-z][a-zA-Z]+$/.test(s);
function add(text, file, jsx) { const t = norm(text); if (t && (jsx ? /[A-Za-z]{2}/.test(t) && !/[<>]/.test(t) : looksLikeUi(t)) && !/^\?|-hint$|h-full|^\{\d+\}$|^\{\d+\} \{\d+\}$/.test(t)) { if (!out.has(t)) out.set(t, new Set()); out.get(t).add(file); } }
function walk(dir) { for (const f of fs.readdirSync(dir)) { const p = path.join(dir, f); if (fs.statSync(p).isDirectory()) walk(p); else if (/\.(tsx|ts)$/.test(f) && !f.endsWith(".d.ts")) scan(p); } }
function scan(file) {
  const src = ts.createSourceFile(file, fs.readFileSync(file, "utf8"), ts.ScriptTarget.Latest, true, file.endsWith("x") ? ts.ScriptKind.TSX : ts.ScriptKind.TS);
  const rel = path.relative(root, file);
  (function visit(n) {
    if (ts.isImportDeclaration(n) || ts.isExportDeclaration(n)) return;
    if (ts.isJsxText(n)) add(n.text, rel, true);
    else if (ts.isJsxAttribute(n) && n.initializer && ts.isStringLiteral(n.initializer)) { if (ATTRS.has(n.name.getText())) add(n.initializer.text, rel); }
    else if (ts.isStringLiteral(n) || ts.isNoSubstitutionTemplateLiteral(n)) {
      const p = n.parent;
      const inClass = p && ts.isJsxAttribute(p) && /class/i.test(p.name.getText());
      const isKey = p && (ts.isPropertyAssignment(p) && p.name === n) || (p && ts.isElementAccessExpression(p));
      const isCallArg = p && ts.isCallExpression(p) && /^(api|fetch|import|require|startsWith|endsWith|includes|get|getItem|setItem|querySelector|addEventListener|replace|split|join|toLocaleString|toLocaleDateString|Intl|matchMedia|cookie)/.test(p.expression.getText().split(".").pop());
      if (!inClass && !isKey && !isCallArg && n.text.includes(" ") || (!inClass && !isKey && !isCallArg && /^[A-Z][a-z]+$/.test(n.text))) add(n.text, rel);
    } else if (ts.isTemplateExpression(n)) {
      // `${n} beds free` -> a pattern with numbered holes: "{0} beds free"
      let k = 0, s = n.head.text; for (const span of n.templateSpans) s += "{" + (k++) + "}" + span.literal.text;
      if (/[A-Za-z]{3}/.test(s.replace(/\{\d+\}/g, "")) && !/(^|\s)(px|py|bg|text|border|rounded)-/.test(s) && !s.includes("/api/") && !s.startsWith("/")) add(s, rel);
    }
    ts.forEachChild(n, visit);
  })(src);
}
walk(root);
let failed = false;

// The matcher itself (src/lib/i18n/match.ts), compiled on the fly with the TypeScript compiler we already use.
const vm = require("vm");
const compiled = ts.transpileModule(fs.readFileSync(path.join(root, "lib", "i18n", "match.ts"), "utf8"),
  { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2020 } }).outputText;
const mod = { exports: {} };
vm.runInNewContext(compiled, { module: mod, exports: mod.exports });
const m = mod.exports.buildMatcher({
  "Log in": "लॉग इन करें", "VJTI": "वीजेटीआई", "about {0}": "लगभग {0}", "{0} bed{1} free": "{0} बेड खाली",
  "· {0} km from {1}": "· {1} से {0} किमी", "{0} (for moving your things)": "{0} (सामान के लिए)",
});
const checks = [
  [" Log in ", " लॉग इन करें "],                      // exact, spaces kept
  ["· 0.4 km from VJTI", "· वीजेटीआई से 0.4 किमी"],     // blanks in a different order; a blank that is itself in the dictionary
  ["3 beds free", "3 बेड खाली"],                       // a short suffix is a value
  ["Kurla (for moving your things)", "Kurla (सामान के लिए)"], // brackets in a key are matched literally
  ["about the deposit, is it refundable?", null],       // people's own words are left alone
  ["Something else entirely", null],
];
for (const [input, want] of checks) {
  if (m(input) !== want) {
    console.error(`matcher: ${JSON.stringify(input)} gave ${JSON.stringify(m(input))}, expected ${JSON.stringify(want)}`);
    failed = true;
  }
}
for (const lang of ["hi", "mr"]) {
  const dict = JSON.parse(fs.readFileSync(path.join(root, "lib", "i18n", lang + ".json"), "utf8"));
  for (const [en, tr] of Object.entries(dict)) {
    const holes = new Set(en.match(/\{\d+\}/g) ?? []);
    if (!tr.trim() || (tr.match(/\{\d+\}/g) ?? []).some((h) => !holes.has(h))) {
      console.error(`[${lang}] broken translation for ${JSON.stringify(en)}: ${JSON.stringify(tr)}`);
      failed = true;
    }
  }
  // Code-like strings (paths, CSS classes, ids) are never shown, so they are not reported.
  const missing = [...out.keys()].filter((t) => !(t in dict) && !/[\/\[\]]|^[a-z-]+-\{\d+\}$|^\{\d+\}-|\b(flex|space-y|translate)\b|^HTTP_|^CampusNest$|^The$|^English$|^best-value$/.test(t));
  console.log(`[${lang}] ${Object.keys(dict).length} translations; ${missing.length} English strings without one${missing.length ? ":" : "."}`);
  missing.slice(0, 50).forEach((t) => console.log("   " + t));
}
process.exit(failed ? 1 : 0);
