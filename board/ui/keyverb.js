import * as selection from "./selection.js";
import { note } from "./interactions.js";
import { ordered } from "./view.js";
import { run } from "./act.js";

/** @param {KeyboardEvent} event @param {boolean} plain @param {(() => void) | undefined} taken */
export const verbKey = (event, plain, taken) => {
  const open = selection.current(ordered());
  let verb = null;
  if (plain && !taken && selection.paneShown()) {
    verb = open?.actions?.find(
      (action) => action.key && action.key === event.key,
    );
  }
  if (!open || !verb) {
    return false;
  }
  event.preventDefault();
  note(`key:${event.key}`, open.id);
  run(open.id, verb.id);
  return true;
};
