import { t } from "./i18n.js";
import { full } from "./time.js";

/** @param {number} millis */
export const duration = (millis) => {
  const minutes = Math.max(0, Math.floor(millis / 60000));
  if (minutes < 60) {
    return `${minutes}m`;
  }
  if (minutes < 1440) {
    return `${Math.floor(minutes / 60)}h`;
  }
  return `${Math.floor(minutes / 1440)}d`;
};

/** @param {number} millis */
export const countdown = (millis) => {
  const seconds = Math.max(0, Math.floor(millis / 1000));
  if (seconds < 60) {
    return `${seconds}s`;
  }
  // CEILING: a ten-minute wait must not read "9m" for its first minute.
  const minutes = Math.ceil(seconds / 60);
  return minutes < 60 ? `${minutes}m` : `${Math.ceil(minutes / 60)}h`;
};

/** @param {{ origin?: string, role?: string }} step */
export const originLabel = (step) =>
  (step.origin === "ACCEPTANCE" && step.role ? step.role : step.origin || "")
    .toLowerCase()
    .replace("_", "-");

/** @param {{ id: string, alias?: string }} task */
export const bothNames = (task) =>
  task.alias ? `${task.alias} \u00b7 ${task.id}` : task.id;

/** @param {{ switches?: Record<string, string> }} task */
export const switchLines = (task) =>
  Object.entries(task.switches || {}).map(([name, said]) => `${name}: ${said}`);

/**
 * @param {{ stop?: { evidence?: string, next?: string, at: number, triage?: string } }} task
 * @returns {string[]}
 */
export const stopLines = (task) =>
  task.stop
    ? [
        task.stop.evidence,
        task.stop.next,
        t("stop.at", { at: full(task.stop.at) }),
        task.stop.triage,
      ].flatMap((line) => (line ? [line] : []))
    : [];

/** @param {string} line */
export const diffLineClass = (line) =>
  /^(\+\+\+|---|diff|index|@@)/.test(line)
    ? "muted"
    : line[0] === "+"
      ? "changed"
      : line[0] === "-"
        ? "removed"
        : "";
