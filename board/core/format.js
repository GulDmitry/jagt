import { full } from "./time.js";
import { t } from "./i18n.js";

const ZERO = 0;
const MILLIS_PER_SECOND = 1000;
const SECONDS_PER_MINUTE = 60;
const MINUTES_PER_HOUR = 60;
const MINUTES_PER_DAY = 1440;
const MILLIS_PER_MINUTE = MILLIS_PER_SECOND * SECONDS_PER_MINUTE;
const DIFF_HEADER = /^(?:\+\+\+|---|diff|index|@@)/u;

/** @param {number} millis */
export const duration = (millis) => {
  const minutes = Math.max(ZERO, Math.floor(millis / MILLIS_PER_MINUTE));
  if (minutes < MINUTES_PER_HOUR) {
    return `${minutes}m`;
  }
  if (minutes < MINUTES_PER_DAY) {
    return `${Math.floor(minutes / MINUTES_PER_HOUR)}h`;
  }
  return `${Math.floor(minutes / MINUTES_PER_DAY)}d`;
};

/** @param {number} millis */
export const countdown = (millis) => {
  const seconds = Math.max(ZERO, Math.floor(millis / MILLIS_PER_SECOND));
  if (seconds < SECONDS_PER_MINUTE) {
    return `${seconds}s`;
  }
  // CEILING: a ten-minute wait must not read "9m" for its first minute.
  const minutes = Math.ceil(seconds / SECONDS_PER_MINUTE);
  if (minutes < MINUTES_PER_HOUR) {
    return `${minutes}m`;
  }
  return `${Math.ceil(minutes / MINUTES_PER_HOUR)}h`;
};

/** @param {{ origin?: string, role?: string }} step */
export const originLabel = (step) => {
  let label = step.origin || "";
  if (step.origin === "ACCEPTANCE" && step.role) {
    label = step.role;
  }
  return label.toLowerCase().replace("_", "-");
};

/** @param {{ id: string, alias?: string }} task */
export const bothNames = (task) => {
  if (task.alias) {
    return `${task.alias} · ${task.id}`;
  }
  return task.id;
};

/** @param {{ switches?: Record<string, string> }} task */
export const switchLines = (task) =>
  Object.entries(task.switches || {}).map(([name, said]) => `${name}: ${said}`);

/** @param {{ stop?: { evidence?: string, next?: string, at: number, triage?: string } }} task @returns {string[]} */
export const stopLines = (task) => {
  if (!task.stop) {
    return [];
  }
  return [
    task.stop.evidence,
    task.stop.next,
    t("stop.at", { at: full(task.stop.at) }),
    task.stop.triage,
  ].flatMap((line) => {
    if (line) {
      return [line];
    }
    return [];
  });
};

/** @type {Record<string, string>} */
const DIFF_CLASSES = { "+": "changed", "-": "removed" };

/** @param {string} line */
export const diffLineClass = (line) => {
  if (DIFF_HEADER.test(line)) {
    return "muted";
  }
  return DIFF_CLASSES[line[ZERO]] || "";
};
