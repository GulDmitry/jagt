import { load, save } from "../core/stored.js";

const KEY = "jagt.flags";

/** @type {{ flagged: Set<string> }} */
const state = {
  flagged: new Set(load(KEY, [])),
};

/** @param {string} taskId */
export const holds = (taskId) => state.flagged.has(taskId);

/** @param {string} taskId */
export const toggle = (taskId) => {
  if (!state.flagged.delete(taskId)) {
    state.flagged.add(taskId);
  }
  save(KEY, [...state.flagged]);
};
