/** @typedef {import("../core/store.js").Task} Task */

const FIRST = 0;
const ONE = 1;

/** @param {Task[]} shown @param {string | null} chosen @param {string | null} linked */
export const current = (shown, chosen, linked) =>
  shown.find((task) => task.id === chosen) ||
  (chosen === null &&
    linked !== null &&
    shown.find((task) => task.alias === linked || task.id === linked)) ||
  shown.find((task) => task.attention === "REQUIRED") ||
  shown[FIRST] ||
  null;

/** @param {Task[]} ordered @param {string | undefined} at @param {number} by */
export const stepTarget = (ordered, at, by) => {
  const from = ordered.findIndex((task) => task.id === at);
  return ordered[Math.min(ordered.length - ONE, Math.max(FIRST, from + by))]
    ?.id;
};

/** @param {Task[]} ordered @param {string | undefined} at */
export const nextRequiredTarget = (ordered, at) => {
  const from = ordered.findIndex((task) => task.id === at);
  const after = from + ONE;
  return [...ordered.slice(after), ...ordered.slice(FIRST, after)].find(
    (task) => task.attention === "REQUIRED",
  )?.id;
};
