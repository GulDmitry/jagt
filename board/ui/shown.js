import * as filters from "./filters.js";
import * as flags from "./flags.js";
import * as order from "./order.js";
import { grouped, manyProjects } from "../components/rows.js";

/** @param {import("../core/store.js").Task[]} tasks */
const shown = (tasks) => order.sorted(filters.shown(tasks));

/** @param {import("../core/store.js").Task[]} tasks */
export const listing = (tasks) => {
  const showing = shown(tasks);
  const many = manyProjects(tasks);
  return {
    groups: grouped(showing, many, (task) => flags.holds(task.id)),
    manyProjects: many,
    shown: showing,
  };
};
