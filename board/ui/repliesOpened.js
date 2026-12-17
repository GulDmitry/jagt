const KEY = "jagt.repliesOpened";
const NONE = 0;

/** @type {{ opened: Record<string, number> }} */
const state = {
  opened: {},
};
try {
  state.opened = JSON.parse(localStorage.getItem(KEY) || "{}");
} catch {
  // Storage blocked
}

/** @param {import("../core/store.js").Task} task */
export const fresh = (task) =>
  (task.repliesWrittenAt || NONE) > (state.opened[task.id] || NONE);

/** @param {import("../core/store.js").Task} task */
export const note = (task) => {
  if (!fresh(task)) {
    return;
  }
  state.opened[task.id] = task.repliesWrittenAt ?? NONE;
  try {
    localStorage.setItem(KEY, JSON.stringify(state.opened));
  } catch {
    // Storage blocked
  }
};
