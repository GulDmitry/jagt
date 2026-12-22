/** @typedef {{ task: string, alias?: string }} About */

/** @param {string} key */
export const href = (key) => `?task=${encodeURIComponent(key)}`;

/** @param {About} about */
export const label = ({ alias, task }) =>
  [alias, task].filter(Boolean).join(" ");
