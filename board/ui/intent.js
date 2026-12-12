import * as store from "../core/store.js";
import { blocked, waitingFor } from "./inflight.js";
import { confirmed } from "./dialogs.js";
import { t } from "../core/i18n.js";
import { toast } from "./toast.js";

/** @param {import("../core/store.js").Task} task @param {string} actionId */
const actionOf = (task, actionId) =>
  (task.actions || []).find((each) => each.id === actionId) || {
    hint: "",
    id: actionId,
    label: actionId,
    readOnly: false,
  };

/**
 * @param {import("../core/store.js").Task} task
 * @param {import("../core/store.js").Action} action
 */
const declined = async (task, action) => {
  const question = (task.confirmations || {})[action.id];
  return Boolean(question) && !(await confirmed(question));
};

/**
 * @param {import("../core/store.js").Task} task
 * @param {import("../core/store.js").Action} action
 */
const running = (task, action) => {
  if (!blocked(task, action)) {
    return false;
  }
  toast(
    t("act.running", { task: task.id, what: waitingFor(task, action) }),
    true,
  );
  return true;
};

/**
 * The task and verb to send, or null once the board has said why not.
 * @param {string} taskId
 * @param {string} actionId
 */
export const intent = async (taskId, actionId) => {
  const task = store.taskById(taskId);
  if (!task) {
    toast(t("act.gone", { task: taskId }), true);
    return null;
  }
  const action = actionOf(task, actionId);
  if (running(task, action)) {
    return null;
  }
  if (await declined(task, action)) {
    return null;
  }
  return { action, task };
};
