import * as store from "../../core/store.js";
/** @typedef {import("../../core/store.js").Task} Task */
/** @typedef {import("../../core/store.js").Action} Action */

/**
 * The first action any task offers that matches, so a legend sample is a verb the board shows.
 *
 * @param {Task[]} tasks
 * @param {(action: Action) => boolean} matches
 */
export const firstOffered = (tasks, matches) =>
  tasks.flatMap((task) => task.actions || []).find(matches);

/** The verbs the cards offer that a legend row draws: the first keyed one and the first set apart. */
export const verbKeyActions = () =>
  [
    firstOffered(store.tasks(), (action) => Boolean(action.key)),
    firstOffered(store.tasks(), (action) => Boolean(action.apart)),
  ].filter((action) => typeof action === "object");
