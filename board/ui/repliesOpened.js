import { load, save } from "../core/stored.js";

const KEY = "jagt.repliesOpened";
const NONE = 0;

/** @type {{ opened: Record<string, number> }} */
const state = {
  opened: load(KEY, {}),
};

/** @param {import("../core/store.js").Task} task */
export const fresh = (task) =>
  (task.repliesWrittenAt || NONE) > (state.opened[task.id] || NONE);

/** @param {import("../core/store.js").Task} task */
export const note = (task) => {
  if (!fresh(task)) {
    return;
  }
  state.opened[task.id] = task.repliesWrittenAt ?? NONE;
  save(KEY, state.opened);
};
