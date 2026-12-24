import { bothNames } from "./format.js";

/**
 * @typedef {import("../shapes.d.ts").Action} Action
 * @typedef {import("../shapes.d.ts").Step} Step
 * @typedef {import("../shapes.d.ts").TaskRepo} TaskRepo
 * @typedef {import("../shapes.d.ts").Watch} Watch
 * @typedef {import("../shapes.d.ts").CardTask} CardTask
 * @typedef {import("../shapes.d.ts").Task} Task
 * @typedef {import("../shapes.d.ts").Verb} Verb
 * @typedef {import("../shapes.d.ts").BranchStrategy} BranchStrategy
 * @typedef {import("../shapes.d.ts").Phase} Phase
 * @typedef {import("../shapes.d.ts").Reach} Reach
 * @typedef {import("../shapes.d.ts").Jobs} Jobs
 * @typedef {import("../shapes.d.ts").Chip} Chip
 * @typedef {import("../shapes.d.ts").AutoReview} AutoReview
 * @typedef {import("../shapes.d.ts").Data} Data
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
