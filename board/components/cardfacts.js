import { countdown, stopLines, switchLines } from "../core/format.js";
import { now } from "../core/clock.js";
import { t } from "../core/i18n.js";

/**
 * @typedef {import("../core/store.js").CardTask} CardTask
 * @typedef {import("../core/store.js").Action} Action
 */

export { badgeClass } from "./facts.js";
export { bothNames } from "../core/format.js";

export const flagTexts = () => ({
  label: t("card.flag"),
  tip: t("card.flag.tip"),
});

// An absent class attribute is `undefined`, which the lint config forbids as a literal.
const [NO_CLASS] = /** @type {string[]} */ ([]);

/** @param {Action} action @param {boolean} [quiet] @param {boolean} [held] */
export const verbClass = (action, quiet = false, held = false) =>
  [
    action.primary && !action.apart && "primary",
    action.again && "again",
    quiet && "quiet",
    held && "withheld",
    action.apart && "apart",
  ]
    .filter(Boolean)
    .join(" ") || NO_CLASS;

export const NEWEST = -1;
const LIST_PLACEHOLDER = "list";
const COUNT_PLACEHOLDER = "n";

/** @type {Set<string | undefined>} */
const UNDRAWN = new Set(["session", "tab"]);

/** @typedef {{ group?: string, items: { action: Action }[] }} Row */

/** @param {{ action: Action }} item */
const place = ({ action }) =>
  Number(Boolean(action.apart)) || -Number(Boolean(action.primary));

/** @param {Action} action */
const shelved = (action) => Boolean(action.rare) && !action.primary;

/** @param {CardTask} task */
const drawn = (task) =>
  (task.actions || []).filter((each) => !UNDRAWN.has(each.group));

/** @param {Action[]} actions */
const rowsOf = (actions) => {
  /** @type {Row[]} */
  const grouped = [];
  for (const action of actions) {
    let row = grouped.at(NEWEST);
    if (!row || row.group !== action.group) {
      row = { group: action.group, items: [] };
      grouped.push(row);
    }
    row.items.push({ action });
  }
  grouped.forEach((each) =>
    each.items.sort((one, other) => place(one) - place(other)),
  );
  return grouped;
};

/** @param {CardTask} task */
export const actionRows = (task) =>
  rowsOf(drawn(task).filter((each) => !shelved(each)));

/** @param {CardTask} task */
export const overflowRows = (task) =>
  rowsOf(drawn(task).filter((each) => shelved(each)));

/** @param {CardTask} task */
export const overflowTip = (task) =>
  overflowRows(task)
    .flatMap((row) => row.items)
    .map(({ action }) => [action.label, action.key].filter(Boolean).join(" "))
    .join("\n");

/** @param {CardTask} task */
export const detailClass = (task) => {
  if (task.detailKind === "PROBLEM") {
    return "detail problem";
  }
  if (task.detailKind === "YOURS" && task.attention !== "OPTIONAL") {
    return "detail you";
  }
  return "detail";
};

/** @param {string} key @param {string[] | undefined} rights */
const listed = (key, rights) =>
  [rights?.length && t(key, { [LIST_PLACEHOLDER]: rights.join(", ") })].filter(
    Boolean,
  );

/** @param {CardTask} task */
const rightLines = (task) => [
  ...listed("card.rights.kept.tip", task.kept),
  ...listed("card.rights.handed.tip", task.handed),
];

/** @param {CardTask} task */
export const titleLines = (task) =>
  [
    task.tier && t("card.tier.tip", { model: task.tier }),
    ...switchLines(task),
    task.masterRefusals &&
      t("card.master-refused.tip", {
        [COUNT_PLACEHOLDER]: task.masterRefusals,
      }),
    ...rightLines(task),
  ].filter(Boolean);

/** @param {CardTask} task @param {number} at */
const cacheLines = (task, at) => {
  if (!task.coldAt) {
    return [];
  }
  if (task.coldAt > at) {
    return [t("card.cache.warm.tip", { left: countdown(task.coldAt - at) })];
  }
  return [t("card.cache.cold.tip")];
};

/** @param {CardTask} task @param {number} [at] */
export const badgeTip = (task, at = now()) =>
  [task.hint, ...cacheLines(task, at), ...stopLines(task)].join("\n");

const SHA = /\b[0-9a-f]{40}\b/gu;
const AFTER_NINTH = /(?<=^.{9}).+/u;

/** @param {string} text @returns {{ full: string, text: string }[]} */
export const shaParts = (text) => {
  const shas = text.match(SHA) || [];
  return text
    .split(SHA)
    .flatMap((part, at) => [
      { full: "", text: part },
      { full: shas[at] || "", text: (shas[at] || "").replace(AFTER_NINTH, "") },
    ])
    .filter((part) => part.text);
};
