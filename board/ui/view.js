import * as flags from "./flags.js";
import * as selection from "./selection.js";
import * as store from "../core/store.js";
import { grouped, manyProjects } from "../components/rows.js";
import { shown } from "./shown.js";

/** @typedef {ReturnType<typeof view>} View */
/** @typedef {Omit<View, "open"> & { open: import("../core/store.js").Task }} OpenView */

/** @type {{ walked: import("../core/store.js").Task[] }} */
const state = {
  walked: [],
};

export const ordered = () => state.walked;

export const view = () => {
  const tasks = store.tasks();
  const showing = shown(tasks);
  const many = manyProjects(tasks);
  const groups = grouped(showing, many, (task) => flags.holds(task.id));
  state.walked = groups.flatMap((group) => group.tasks);
  const open = selection.current(state.walked);
  return {
    flagged: Boolean(open && flags.holds(open.id)),
    groups,
    logStands: selection.logStands(),
    manyProjects: many,
    now: Date.now(),
    open,
    shown: showing,
    tasks,
  };
};
