/** @typedef {import("../core/store.js").Task} Task */

/** @param {Task} task @param {string} needle */
const matches = (task, needle) =>
  [task.alias, task.id, task.title].some((field) =>
    (field || "").toLowerCase().includes(needle),
  );

export const MINE = "is:mine";

/** @param {string} text */
const parse = (text) => {
  const words = text.trim().toLowerCase().split(/\s+/u).filter(Boolean);
  return {
    mine: words.includes(MINE),
    needle: words.filter((word) => word !== MINE).join(" "),
  };
};

/** @param {Task[]} tasks @param {string} text */
export const byText = (tasks, text) => {
  const { mine, needle } = parse(text);
  return tasks.filter(
    (task) =>
      (!mine || task.attention === "REQUIRED") &&
      (!needle || matches(task, needle)),
  );
};

/** @param {Task[]} tasks @param {ReadonlySet<string>} phases */
export const byPhases = (tasks, phases) =>
  tasks.filter((task) => !phases.size || phases.has(task.phase ?? ""));
