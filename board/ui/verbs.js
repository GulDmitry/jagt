import * as quiet from "./quiet.js";
import * as tabs from "./tabs.js";
import { api, refusal } from "../core/api.js";
import { refresh } from "./refresh.js";
import { toast } from "./toast.js";

/** @param {string} verbId */
export const runGlobal = async (verbId) => {
  try {
    const result = await api(`/api/commands/${encodeURIComponent(verbId)}`, {
      method: "POST",
    });
    toast(result.message);
  } catch (error) {
    toast(refusal(error), true);
  } finally {
    await refresh();
  }
};

/**
 * @param {import("../core/store.js").Task} task
 * @param {import("../core/store.js").Action} action
 * @param {string} project
 */
const actionUrl = (task, action, project) => {
  let named = "";
  if (project) {
    named = `&project=${encodeURIComponent(project)}`;
  }
  return `/api/tasks/actions/${action.id}?task=${encodeURIComponent(task.id)}${named}`;
};

/**
 * @param {import("../core/store.js").Task} task
 * @param {import("../core/store.js").Action} action
 * @param {{ quiet?: boolean, message: string } & import("../core/tasklink.js").About} result
 */
const posted = (task, action, result) => {
  if (action.id === "code") {
    tabs.choose("code");
  }
  if (result.quiet) {
    quiet.mark(task, action, result.message);
  }
  toast(result.message, false, result);
};

/**
 * @param {import("../core/store.js").Task} task
 * @param {import("../core/store.js").Action} action
 * @param {string} project
 */
export const post = async (task, action, project) => {
  quiet.clear(task, action);
  try {
    posted(
      task,
      action,
      await api(actionUrl(task, action, project), { method: "POST" }),
    );
  } catch (error) {
    toast(refusal(error), true, { alias: task.alias, task: task.id });
  }
};
