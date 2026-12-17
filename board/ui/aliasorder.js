/** @typedef {import("../core/store.js").Task} Task */

// An alias-less task sorts after every aliased one, as `-` reads on the card. `numeric` is what puts p2 before p10.
/** @param {Task} task */
const unaliased = (task) => Number(!task.alias);

/** @param {Task} left @param {Task} right */
export const compare = (left, right) =>
  unaliased(left) - unaliased(right) ||
  (left.alias || "").localeCompare(right.alias || "", "en", { numeric: true });

/** @param {Task[]} tasks */
export const byAlias = (tasks) => [...tasks].sort(compare);
