import { countdown } from "../core/format.js";
import { full } from "../core/time.js";
import { t } from "../core/i18n.js";
import { when } from "./html.js";

const NONE = 0;
const SEVERAL = 1;
const COUNT_PLACEHOLDER = "n";

/**
 * @typedef {import("../core/store.js").Watch} Watch
 * @typedef {import("../core/store.js").TaskRepo} TaskRepo
 * @typedef {import("../core/store.js").Step} Step
 * @typedef {import("../core/store.js").Action} Action
 * @typedef {{ line: string, stalled?: boolean }} Stalled
 */

/** @param {Watch | null | undefined} watch @param {number} now */
export const watchLine = (watch, now) => {
  if (!watch?.note) {
    return null;
  }
  if (watch.state === "WATCHING") {
    const remaining = watch.nextPollAt - now;
    const left = when(remaining <= NONE, t("due"), countdown(remaining));
    return { line: t("meta.next-poll", { when: left }) };
  }
  return { line: `${watch.label} — ${watch.note}`, stalled: true };
};

// Equality, not negation: a projection missing the field would throw and blank the board.
/** @param {CardTask} task */
export const marked = (task) =>
  ["RED", "RUNNING", "GREEN"].includes(task.pipeline);

/** @param {...(string | false | null | undefined)} names */
export const classes = (...names) => names.filter(Boolean).join(" ");

/** @param {CardTask} task */
export const paused = (task) => task.stop?.kind === "PAUSE";

/** @param {CardTask} task */
const ringless = (task) => paused(task) || task.stop?.kind === "BROKEN";

/** @param {CardTask} task @param {unknown} stalled */
export const ringed = (task, stalled) => Boolean(stalled) && !ringless(task);

/** @param {CardTask} task @param {unknown} stalled @param {boolean} [live] */
export const statusClass = (task, stalled, live = false) =>
  classes(
    "status",
    ringed(task, stalled) && "stalled",
    paused(task) && "paused",
    live && "live",
  );

/** @param {CardTask} task */
export const badgeClass = (task) => {
  const kind = task.stop?.kind;
  if (kind === "PAUSE") {
    return "badge optional paused";
  }
  if (kind === "BROKEN" || task.detailKind === "PROBLEM") {
    return "badge problem";
  }
  if (kind === "GUARD") {
    return "badge required stop";
  }
  return `badge ${task.attention.toLowerCase()}`;
};

/** @param {CardTask} task */
export const shownRepos = (task) => {
  const { repos } = /** @type {{ repos: TaskRepo[] }} */ (task);
  const requested = repos.filter((repo) => repo.reviewRequestUrl);
  if (requested.length) {
    return requested;
  }
  return repos;
};

/** @param {number | undefined} openedAt */
const openedLine = (openedAt) => {
  if (openedAt && openedAt > NONE) {
    return t("meta.request.opened", { at: full(openedAt) });
  }
  return t("meta.request.undated");
};

/** @param {CardTask} task */
const shipCount = (task) =>
  /** @type {Step[]} */ (task.history).filter(
    (step) => step.status === "SHIPPING",
  ).length;

/** @param {CardTask} task @param {number | undefined} openedAt @param {Stalled | null} watch */
export const requestLines = (task, openedAt, watch) =>
  [
    openedLine(openedAt),
    typeof task.approved === "boolean" &&
      t(when(task.approved, "meta.approved", "meta.not-approved")),
    shipCount(task) > SEVERAL &&
      t("meta.shipped", { [COUNT_PLACEHOLDER]: shipCount(task) }),
    !marked(task) &&
      t("meta.checks", { said: task.pipelineSaid || t("meta.checks.unread") }),
    watch?.line,
  ].filter(Boolean);

/** @param {CardTask} task @param {Stalled | null} stalled */
export const statusTip = (task, stalled) => {
  const live =
    task.deployed &&
    !(/** @type {Action[]} */ (task.actions).some((action) => action.again));
  const parts = [
    stalled?.line,
    task.waiting,
    task.unverified?.length &&
      t("meta.unverified", { checks: task.unverified.join(", ") }),
    live && t("meta.live"),
    task.withheld?.length &&
      t("card.withheld.tip", { list: task.withheld.join(", ") }),
    task.parts?.join("\n"),
  ];
  return { live, tip: parts.filter(Boolean).join("\n\n") };
};
