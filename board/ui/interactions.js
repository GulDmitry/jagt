import * as store from "../core/store.js";
import { closest, within } from "../core/dom.js";
import { fitted, named } from "./controlname.js";
import { api } from "../core/api.js";
import { now } from "../core/clock.js";

const BATCH = 50;
const FIRST = 0;
const SETTLE = 2000;

/** @type {{ queue: { at: number, control: string, status: string | null }[], due: number, required: Set<string> | null, jobsFailed: boolean, sighting: boolean }} */
const state = {
  due: 0,
  jobsFailed: false,
  queue: [],
  required: null,
  sighting: !navigator.locks,
};

const flush = () => {
  clearTimeout(state.due);
  state.due = 0;
  if (!state.queue.length) {
    return;
  }
  const presses = state.queue.splice(FIRST, BATCH);
  api("/api/interactions", {
    body: JSON.stringify({ presses }),
    headers: { "Content-Type": "application/json" },
    keepalive: true,
    method: "POST",
  }).catch(() => null);
};

/** @param {string | null} name @param {string} [taskId] */
export const note = (name, taskId) => {
  const control = name && fitted(name);
  if (!control) {
    return;
  }
  state.queue.push({
    at: now(),
    control,
    status: (taskId && store.taskById(taskId)?.status) || null,
  });
  if (state.queue.length >= BATCH) {
    flush();
  } else if (!state.due) {
    state.due = setTimeout(flush, SETTLE);
  }
};

navigator.locks?.request(
  "jagt-sightings",
  () =>
    new Promise(() => {
      state.sighting = true;
    }),
);

/** @param {import("../core/store.js").Task[]} tasks @param {boolean} failing */
export const watch = (tasks, failing) => {
  if (failing && !state.jobsFailed) {
    note("shown:jobs-failed");
  }
  state.jobsFailed = failing;
  if (!tasks.length) {
    return;
  }
  const required = new Set(
    tasks
      .filter((task) => task.attention === "REQUIRED")
      .map((task) => task.id),
  );
  const before = state.required;
  if (before && state.sighting) {
    tasks
      .filter((task) => required.has(task.id) && !before.has(task.id))
      .forEach((task) => note("shown:required", task.id));
  }
  state.required = required;
};

document.addEventListener(
  "click",
  (event) => {
    const control = closest(event, "button, a, input[type=checkbox], select");
    if (control) {
      note(
        named(control),
        within(control, "[data-task]")?.dataset.task ||
          within(control, "[data-row]")?.dataset.row,
      );
    }
  },
  true,
);
document.addEventListener(
  "submit",
  (event) => event.target instanceof HTMLElement && note(named(event.target)),
  true,
);
window.addEventListener("pagehide", flush);
