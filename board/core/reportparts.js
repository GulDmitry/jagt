// Only http(s) becomes a link: this text comes from an agent, a model and a hand-edited file.
const WEB_LINK = /https?:\/\/[^\s<>"'`)\]]+/gu;
const HEAD = /^(?<lead>\s*\d+ · )(?<verdict>[^·]+)(?<tail>· .*)$/u;
const QUOTE = /^\s*>/u;
const TRAILING_PUNCTUATION = /[.,;:!?]+$/u;
const REGEX_SYNTAX = /[.*+?^${}()|[\]\\]/gu;
const PAIR = 2;
const ZERO = 0;
/** @type {Record<string, string>} */
const TONE = { FIXED: "ok", QUESTION: "you" };

/**
 * @typedef {{ kind: string, text?: string, href?: string, tone?: string, parts?: Part[] }} Part
 */

/** @param {string} line @returns {Part[]} */
const linked = (line) => {
  /** @type {Part[]} */
  const parts = [];
  let at = ZERO;
  for (const found of line.matchAll(WEB_LINK)) {
    // A URL ending a sentence keeps that sentence's punctuation out of the href.
    const url = found[ZERO].replace(TRAILING_PUNCTUATION, "");
    if (found.index > at) {
      parts.push({ kind: "text", text: line.slice(at, found.index) });
    }
    parts.push({ href: url, kind: "link", text: url });
    at = found.index + url.length;
  }
  parts.push({ kind: "text", text: line.slice(at) });
  return parts;
};

/** @param {string} line @returns {Part[]} */
const marked = (line) => {
  const head = HEAD.exec(line);
  if (head?.groups) {
    const { lead, tail, verdict } = head.groups;
    return [
      {
        kind: "block",
        parts: [
          { kind: "text", text: lead },
          {
            kind: "verdict",
            text: verdict,
            tone: TONE[verdict.trim()] || "muted",
          },
          ...linked(tail),
        ],
      },
    ];
  }
  if (QUOTE.test(line)) {
    return [{ kind: "quote", parts: linked(line) }];
  }
  return linked(line);
};

/** @param {string[]} ids */
const named = (ids) =>
  new RegExp(
    `(?<![\\w-])(?<id>${ids.map((id) => id.replace(REGEX_SYNTAX, "\\$&")).join("|")})(?![\\w-])`,
    "u",
  );

/** @param {Part} part @param {string[]} ids @returns {Part[]} */
const tasked = (part, ids) => {
  if (part.kind !== "text" || !ids.length) {
    return [part];
  }
  return (part.text ?? "").split(named(ids)).map((text, at) => {
    if (at % PAIR) {
      return { kind: "task", text };
    }
    return { kind: "text", text };
  });
};

/** @param {string} line @param {number} index @returns {Part[]} */
const numbered = (line, index) => {
  if (index) {
    return [{ kind: "text", text: "\n" }, ...marked(line)];
  }
  return marked(line);
};

/** @param {string} said @param {string[]} [ids] @returns {Part[]} */
export const reportParts = (said, ids = []) =>
  said
    .trimEnd()
    .split("\n")
    .flatMap(numbered)
    .flatMap((part) => tasked(part, ids));
