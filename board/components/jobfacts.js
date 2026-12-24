import { countdown } from "../core/format.js";
import { t } from "../core/i18n.js";

/**
 * @typedef {{ id: string, serves: string, describe: string, running?: boolean, lastError?: string | null, lastStartedAt?: number | null, nextRunAt?: number | null, summary?: string | null }} Job
 */

/** @param {number | null | undefined} at @param {number} now */
export const ago = (at, now) => {
  if (at) {
    return t("jobs.ago", { when: countdown(now - at) });
  }
  return t("jobs.not-yet");
};

/** @param {Job} job */
export const dot = (job) => {
  if (job.lastError) {
    return "red";
  }
  if (job.running) {
    return "running";
  }
  if (job.lastStartedAt) {
    return "green";
  }
  return "";
};

/** @param {Job} job */
export const verdict = (job) => {
  if (job.lastError) {
    return t("jobs.failed");
  }
  if (job.running) {
    return t("jobs.running");
  }
  if (job.lastStartedAt) {
    return t("jobs.fine");
  }
  return t("jobs.never");
};

/** @param {Job} job */
export const summaryOf = (job) => {
  if (job.lastError) {
    return "";
  }
  return job.summary ?? "";
};

/** @param {Job} job @param {number} now */
export const next = (job, now) => {
  if (!job.nextRunAt) {
    if (job.lastStartedAt) {
      return t("jobs.not-again");
    }
    return t("jobs.at-start");
  }
  if (job.nextRunAt <= now) {
    return t("due");
  }
  return t("jobs.in", { when: countdown(job.nextRunAt - now) });
};

/** @param {Job[]} jobs */
export const tables = (jobs) =>
  [...new Set(jobs.map((job) => job.serves))].map((group) => ({
    group,
    jobs: jobs
      .filter((job) => job.serves === group)
      .sort(
        (one, other) =>
          Number(Boolean(other.lastError)) - Number(Boolean(one.lastError)),
      ),
  }));
