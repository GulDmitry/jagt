/**
 * @typedef {import("../core/store.js").Action} Action
 * @typedef {import("../core/store.js").Task} CardTask
 */

import { now } from "../core/clock.js";

const MINUTE = 60000;
export const MOMENT = now();
const FIRST_ORDINAL = 1;
/** @param {number} at */
export const ordinal = (at) => at + FIRST_ORDINAL;
/** @param {{ minutes: number }} span */
export const ago = (span) => MOMENT - span.minutes * MINUTE;
/** @param {{ minutes: number }} span */
export const ahead = (span) => MOMENT + span.minutes * MINUTE;
/**
 * @param {string} id
 * @param {string} label
 * @param {string} group
 * @param {Partial<Action>} [extra]
 * @returns {Action}
 */
export const verb = (id, label, group, extra) => ({
  apart: id === "done",
  group,
  hint: label,
  id,
  label,
  ...extra,
});
export const lift = verb("lift", "Lift stop", "flow", {
  hint: "lift the stop on this task: auto-review and the arbiter may move it again; a repeated failure restarts the session on the next model tier",
  primary: true,
});
export const tools = [
  verb("code", "Code", "tab"),
  verb("diff", "Diff", "tab"),
  verb("focus", "Focus", "tool", { key: "f", onRow: true }),
  verb("respawn", "Restart agent", "tool", { rare: true }),
];
/**
 * @param {Partial<CardTask> & { id: string, statusLabel: string }} fields
 * @returns {CardTask}
 */
const task = (fields) => ({
  actions: [verb("done", "Done", "flow"), ...tools],
  attention: "NONE",
  history: [
    { at: ago({ minutes: 90 }), label: "starting", status: "NEW" },
    { at: ago({ minutes: 80 }), label: "agent working", status: "IN_PROGRESS" },
  ],
  owner: "NONE",
  pipeline: "NONE",
  project: "alpha",
  repos: [{ project: "alpha" }],
  statusSince: ago({ minutes: 12 }),
  ...fields,
});
/**
 * @param {string} name
 * @param {Parameters<typeof task>[0]} fields
 * @param {{ manyProjects?: boolean, flagged?: boolean, blocked?: Set<string>, now?: number, offers?: { part?: string }[] }} [extra]
 */
export const card = (name, fields, extra) => ({
  name,
  props: {
    blocked: new Set(),
    flagged: false,
    manyProjects: false,
    now: MOMENT,
    offers: [],
    task: task(fields),
    ...extra,
  },
});
