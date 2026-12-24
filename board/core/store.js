import { bothNames } from "./format.js";

/**
 * @typedef {{ id: string, label: string, group?: string, hint?: string, key?: string, primary?: boolean, again?: boolean, apart?: boolean, rare?: boolean, onRow?: boolean, readOnly?: boolean }} Action
 * @typedef {{ status: string, at: number, label?: string, why?: string, origin?: string, role?: string }} Step
 * @typedef {{ project: string, reviewRequestUrl?: string }} TaskRepo
 * @typedef {{ state?: string, note?: string, label?: string, nextPollAt: number }} Watch
 * @typedef {{
 *   id: string, alias?: string, title?: string, project: string, repos?: TaskRepo[], phase?: string,
 *   confirmations?: Record<string, string>, repliesWrittenAt?: number,
 *   owner: string, attention: string, ask?: string, hint?: string, detail?: string, detailKind?: string,
 *   tier?: string, masterRefusals?: number, ticketUrl?: string, status?: string, statusLabel: string, statusSince: number,
 *   actions?: Action[], history?: Step[], switches?: Record<string, string>,
 *   stop?: { kind?: string, reason?: string, evidence?: string, next?: string, at: number, triage?: string },
 *   reviewRequestUrl?: string, requestOpenedAt?: number, approved?: boolean | null,
 *   pipeline: string, pipelineSaid?: string, pipelineUnread?: boolean,
 *   autoReview?: Watch | null, waiting?: string, activity?: string | null, unverified?: string[], parts?: string[], handed?: string[], kept?: string[], coldAt?: number, asking?: boolean, options?: string[], pick?: string | null, deployed?: boolean, flagged?: boolean
 * }} CardTask
 */

/**
 * @typedef {CardTask} Task
 * @typedef {{ id: string, part?: string, aliases?: string[], takesTask?: boolean, takesProject?: boolean, hint?: string, report?: boolean, aboutOneTask?: boolean, confirmation?: string }} Verb
 * @typedef {{ id: string, hint: string }} BranchStrategy
 * @typedef {{ id: string, label: string }} Phase
 * @typedef {{ said: string, fix: string[], retryAt?: number, driver?: string, host?: string, scope?: { need: string, project: string, variable: string } }} Reach
 * @typedef {{ failing: string[], count: number, nextRunAt?: number }} Jobs
 * @typedef {{ key: string, verb: string | null, kind: "NOTE" | "PAUSED" | "STALLED" | "BAD", at: number | null, detail?: string }} Chip
 * @typedef {{ summary: string | null, enabled: boolean }} AutoReview
 * @typedef {{
 *   tasks: Task[], projects: string[], autoReview: AutoReview, jobs: Jobs | null, chips: Chip[], roleLogs: string[],
 *   assistant: null, reach: Reach[], verbs: Verb[], branchStrategies: BranchStrategy[],
 *   phases: Phase[], offers: Record<string, string[]>
 * }} Data
 */

/** @type {Data} */
const data = {
  assistant: null,
  autoReview: { enabled: false, summary: "" },
  branchStrategies: [],
  chips: [],
  jobs: null,
  offers: {},
  phases: [],
  projects: [],
  reach: [],
  roleLogs: [],
  tasks: [],
  verbs: [],
};

export const tasks = () => data.tasks;
export const projects = () => data.projects;
export const branchStrategies = () => data.branchStrategies;
export const phases = () => data.phases;
export const autoReview = () => data.autoReview;
export const jobs = () => data.jobs;
export const chips = () => data.chips;
export const roleLogs = () => data.roleLogs;
export const reach = () => data.reach;
export const verbs = () => data.verbs;
/** @param {Task} task */
export const offersOn = (task) => data.offers[task.id] || [];

/** @param {Task} task @param {string} part */
export const offerFor = (task, part) =>
  data.verbs.find(
    (verb) => verb.part === part && offersOn(task).includes(verb.id),
  );

/** @param {string} name */
export const taskFor = (name) =>
  data.tasks.find((task) => task.id === name || (task.alias || "") === name);

// An empty reference names no task: the loose lookup would hand it the first alias-less task.
/** @param {string} ref */
export const nameOf = (ref) => {
  if (!ref) {
    return ref;
  }
  const task = taskFor(ref);
  if (task) {
    return bothNames(task);
  }
  return ref;
};

/** @param {string} id */
export const taskById = (id) => data.tasks.find((task) => task.id === id);

/** @param {Partial<Data>} next */
export const set = (next) => {
  Object.assign(data, next);
};
