import * as glance from "./glance.js";
import * as store from "../core/store.js";
import { watch } from "./interactions.js";

/** @param {import("../core/store.js").Task[]} tasks */
export const status = (tasks) => {
  glance.render({
    broken:
      tasks.some((task) => task.detailKind === "PROBLEM") ||
      Boolean(store.jobs()?.failing.length) ||
      store
        .chips()
        .some((chip) => chip.kind === "BAD" || chip.kind === "STALLED") ||
      Boolean(store.reach().length),
    waiting: tasks.filter((task) => task.attention === "REQUIRED").length,
  });
  watch(tasks, Boolean(store.jobs()?.failing.length));
};
