import { ask, judge } from "./verdict.js";
import { interpret } from "./interpret.js";
import { routeLine } from "./route.js";
import { stateArrived } from "./refreshverbs.js";
import { tier1 } from "./tier1.js";

const form = /** @type {HTMLFormElement} */ (
  document.getElementById("palette")
);
const opener = /** @type {HTMLElement} */ (
  document.getElementById("open-palette")
);

/** @typedef {{ partFor: (part?: string) => import("./execute.js").Part }} Forms */

/** @type {{ forms: Forms }} */
const state = {
  forms: { partFor: () => ({}) },
};

/** @param {Forms} wired */
export const wire = (wired) => {
  state.forms = wired;
};

export const isOpen = () => !form.hidden;

/** @param {boolean} open */
const show = (open) => {
  form.hidden = !open;
  opener.setAttribute("aria-pressed", String(open));
  if (open) {
    ask.focus();
    ask.select();
  }
};

export const close = () => {
  const wasOpen = isOpen();
  show(false);
  return wasOpen;
};

export const toggle = () => {
  show(Boolean(form.hidden));
  judge();
};

const clear = () => {
  ask.value = "";
  close();
};

ask.addEventListener("input", judge);
opener.onclick = toggle;

form.onsubmit = async (event) => {
  event.preventDefault();
  await stateArrived;
  const { route, parsed } = routeLine(ask.value);
  if (route === "judge") {
    return;
  }
  if (route === "run" && parsed) {
    await tier1(parsed, { clear, form, partFor: state.forms.partFor });
    return;
  }
  await interpret(form, ask.value, clear);
};
