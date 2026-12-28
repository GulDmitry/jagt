import * as selection from "./selection.js";
import { letters } from "./letters.js";
import { note } from "./interactions.js";
import { ordered } from "./view.js";
import { render } from "./render.js";

/** @param {Event} event @param {string} selector */
const inside = (event, selector) =>
  event.target instanceof Element && event.target.closest(selector);

/** @param {() => void} letter @param {KeyboardEvent} event */
const press = (letter, event) => {
  const inList = Boolean(inside(event, "#tasks"));
  letter();
  render();
  if (inList) {
    selection.focusSelected();
  }
};

/** @param {KeyboardEvent} event @param {boolean} plain */
export const letterKey = (event, plain) => {
  const letter = plain && letters[event.key];
  if (!letter) {
    return false;
  }
  event.preventDefault();
  note(`key:${event.key}`, selection.current(ordered())?.id);
  press(letter, event);
  return true;
};

/** @param {KeyboardEvent} event */
export const enterKey = (event) => {
  if (event.key !== "Enter" || inside(event, "button, a")) {
    return false;
  }
  const open = selection.current(ordered());
  if (open) {
    selection.choose(open.id);
  }
  render();
  return true;
};
