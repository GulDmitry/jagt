import * as launch from "./launch.js";
import * as selection from "./selection.js";
import { note } from "./interactions.js";
import { ordered } from "./view.js";
import { render } from "./render.js";

const FORWARD = 1;
const BACKWARD = -1;

/** @param {Event} event @param {string} selector */
const inside = (event, selector) =>
  event.target instanceof Element && event.target.closest(selector);

/** @type {Record<string, () => void>} */
export const letters = Object.fromEntries([
  ["j", () => selection.step(ordered(), FORWARD)],
  ["k", () => selection.step(ordered(), BACKWARD)],
  ["n", () => selection.nextRequired(ordered())],
  ["t", () => launch.open()],
]);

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
