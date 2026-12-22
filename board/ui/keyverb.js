import * as selection from "./selection.js";
import { letters } from "./letters.js";
import { note } from "./interactions.js";
import { ordered } from "./view.js";
import { run } from "./act.js";

/** @param {KeyboardEvent} event @param {boolean} plain */
export const verbKey = (event, plain) => {
  const open = selection.current(ordered());
  let verb = null;
  if (plain && !letters[event.key] && selection.paneShown()) {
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
