import { api } from "./api";

let rules: { pattern: string; warning: string } | undefined;

export async function messageWarning(message: string) {
  if (!message.trim()) return null;
  rules ??= await api<{ pattern: string; warning: string }>("/api/v1/message-rules");
  const blocked = new RegExp(rules.pattern, "u");
  const text = message.normalize("NFKC").toLowerCase().replace(/\p{Cf}/gu, "")
    .replaceAll("0", "o").replaceAll("1", "i").replaceAll("3", "e")
    .replace(/[4@]/g, "a").replace(/[5$]/g, "s");
  return blocked.test(text) || blocked.test(text.replace(/[._*-]/g, "")) ? rules.warning : null;
}
