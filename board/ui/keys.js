import * as filters from "./filters.js";
import * as palette from "./palette.js";
import { enterKey, letterKey, letters } from "./keyletter.js";
import { escapeKey } from "./keyclose.js";
import { verbKey } from "./keyverb.js";

/** @param {EventTarget | null} target */
const typingInto = (target) =>
  target instanceof HTMLInputElement ||
  target instanceof HTMLTextAreaElement ||
  target instanceof HTMLSelectElement;

/** @param {KeyboardEvent} event */
const toggling = (event) =>
  (event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k";

/** @param {KeyboardEvent} event */
const focusFilter = (event) => {
  if (event.key !== "/") {
    return false;
  }
  event.preventDefault();
  filters.box.focus();
  return true;
};

/** @param {KeyboardEvent} event */
const claimed = (event) => {
  if (toggling(event)) {
    event.preventDefault();
    palette.toggle();
    return true;
  }
  if (typingInto(event.target) && event.key !== "Escape") {
    return true;
  }
  return focusFilter(event);
};

document.addEventListener("keydown", (event) => {
  if (document.querySelector("dialog[open]") || claimed(event)) {
    return;
  }
  const plain = !event.metaKey && !event.ctrlKey && !event.altKey;
  [
    () => verbKey(event, plain, letters[event.key]),
    () => letterKey(event, plain),
    () => enterKey(event),
    () => escapeKey(event),
  ].some((handle) => handle());
});
