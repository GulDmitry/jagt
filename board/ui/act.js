import { hold, release } from "./inflight.js";
import { refocus, render } from "./render.js";
import { intent } from "./intent.js";
import { post } from "./verbs.js";
import { refresh } from "./refresh.js";

/** @param {{ id: string }} task @param {{ id: string }} action */
const focusedOn = (task, action) => {
  if (document.activeElement?.closest?.("#board")) {
    return { action: action.id, task: task.id };
  }
  return null;
};

/** @param {Parameters<typeof release>[0]} task @param {Parameters<typeof release>[1]} action @param {ReturnType<typeof focusedOn>} pressed */
const settle = async (task, action, pressed) => {
  release(task, action);
  await refresh();
  if (pressed) {
    refocus(pressed);
  }
};

/** @param {string} taskId @param {string} actionId @param {string} [project] */
export const run = async (taskId, actionId, project = "") => {
  const chosen = await intent(taskId, actionId);
  if (!chosen) {
    return;
  }
  const { task, action } = chosen;
  const pressed = focusedOn(task, action);
  hold(task, action);
  render();
  try {
    await post(task, action, project);
  } finally {
    await settle(task, action, pressed);
  }
};
