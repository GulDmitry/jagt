import * as store from "../core/store.js";
import { blocked } from "./inflight.js";

/** @param {import("../core/store.js").Task} task */
export const offersOn = (task) =>
  store.offersOn(task).flatMap((id) => {
    const verb = store.verbs().find((each) => each.id === id);
    if (verb) {
      return [{ hint: verb.hint, id, part: verb.part }];
    }
    return [];
  });

/** @param {import("../core/store.js").Task} task */
export const blockedOn = (task) =>
  new Set(
    (task.actions || [])
      .filter((action) => blocked(task, action))
      .map((action) => action.id),
  );

export { sayingOn } from "./quiet.js";
