import { load, save } from "../core/stored.js";

const KEY = "jagt.seen";

/** @type {{ seen: Record<string, number> }} */
const state = {
  seen: load(KEY, {}),
};

/** @param {import("../core/store.js").Task[]} tasks @param {import("../core/store.js").Task | null} open */
export const note = (tasks, open) => {
  if (!tasks.length) {
    return;
  }
  const next = Object.fromEntries(
    tasks.map((task) => [task.id, state.seen[task.id] ?? task.statusSince]),
  );
  if (open) {
    next[open.id] = open.statusSince;
  }
  const changed = JSON.stringify(next) !== JSON.stringify(state.seen);
  state.seen = next;
  if (changed) {
    save(KEY, next);
  }
};

/** @param {import("../core/store.js").Task} task */
export const changed = (task) =>
  Object.hasOwn(state.seen, task.id) &&
  state.seen[task.id] !== task.statusSince;
