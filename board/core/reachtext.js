import { countdown } from "./format.js";
import { now } from "./clock.js";
import { t } from "./i18n.js";

const NONE = 0;

/** @param {number} due */
const left = (due) => {
  if (due > NONE) {
    return countdown(due);
  }
  return t("due");
};

/** @param {number | null | undefined} at */
export const nextRun = (at) => {
  if (at) {
    return left(at - now());
  }
  return "-";
};

/** @param {import("./store.js").Reach} one */
const reachLine = (one) => {
  let line = one.said;
  if (one.scope?.project) {
    line = `${t("header.reach.row", {
      driver: one.driver,
      host: one.host,
      project: one.scope.project,
    })}\n${line}`;
  }
  if (one.fix.length) {
    line += `\n${t("header.reach.fix", { fix: one.fix.join(" ") })}`;
  }
  if (one.scope?.variable) {
    line += `\n${t("header.reach.variable", { variable: one.scope.variable })}`;
  }
  if (one.retryAt) {
    line += `\n${t("header.reach.next", { next: nextRun(one.retryAt) })}`;
  }
  return line;
};

/** @param {import("./store.js").Reach[]} lost */
export const reachText = (lost) =>
  `${lost.map(reachLine).join("\n")}\n${t("header.reach.clears")}`;
