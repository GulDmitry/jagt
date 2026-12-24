import * as tabs from "./tabs.js";
import { pressKey, refusal, runTo, sayTo, sayToWindow } from "../core/api.js";
import { render } from "./render.js";
import { sending } from "./submit.js";
import { toast } from "./toast.js";

/** @param {string} task @param {string} key */
export const press = (task, key) =>
  pressKey(task, key)
    .then(
      () => tabs.forget(),
      (error) => toast(refusal(error), true, { task }),
    )
    .then(render);

/** @param {HTMLElement | SVGElement} chip */
export const fill = (chip) => {
  const field = chip.closest(".dock")?.querySelector("input[name=line]");
  if (field instanceof HTMLInputElement) {
    field.value = chip.dataset.answer || "";
    field.focus();
  }
};

/**
 * @param {HTMLFormElement} form
 * @param {SubmitEvent} event
 */
const senderFor = (form, event) => {
  if (form.dataset.window) {
    return sayToWindow;
  }
  if (event.submitter?.hasAttribute("data-run")) {
    return runTo;
  }
  return sayTo;
};

/** @param {Event} event */
const formOf = (event) => {
  if (event.target instanceof Element) {
    const form = event.target.closest("form[data-say]");
    if (form instanceof HTMLFormElement) {
      return form;
    }
  }
  return null;
};

/** @param {HTMLFormElement} form */
const lineOf = (form) => {
  const field = form.elements.namedItem("line");
  if (field instanceof HTMLInputElement) {
    return field.value.trim();
  }
  return "";
};

/** @type {HTMLElement} */ (document.getElementById("board")).addEventListener(
  "submit",
  (event) => {
    const form = formOf(event);
    if (!form) {
      return;
    }
    event.preventDefault();
    const line = lineOf(form);
    if (!line) {
      return;
    }
    const send = senderFor(form, event);
    sending(form, {
      done: () => {
        form.reset();
        tabs.forget();
        render();
      },
      send: () => send(form.dataset.window || form.dataset.say || "", line),
      waiting: "sending…",
    });
  },
);
