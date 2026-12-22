import { refusal } from "../core/api.js";
import { submitButton } from "../core/dom.js";
import { toast } from "./toast.js";

/** @typedef {{ message: string } & import("../core/tasklink.js").About} Result */
/** @typedef {{ waiting: string, send: () => Promise<Result>, done?: (result: Result) => void, problem?: () => string | null, inline?: (failure: unknown) => void }} Sending */

/** @type {{ afterwards: () => Promise<unknown> }} */
const held = {
  afterwards: () => Promise.resolve(null),
};

/** @param {() => Promise<unknown>} read */
export const onSent = (read) => {
  held.afterwards = read;
};

/**
 * @param {unknown} failure
 * @param {Element | null} state
 * @param {Sending["inline"]} inline
 * @returns {boolean} whether the reason stays in the form
 */
const refused = (failure, state, inline) => {
  if (!inline || !state) {
    toast(refusal(failure), true);
    return false;
  }
  state.textContent = refusal(failure);
  state.classList.add("bad");
  inline(failure);
  return true;
};

/** @param {Element | null} state @param {Sending["problem"]} problem */
const blockedBy = (state, problem) => {
  const blocked = problem?.();
  state?.classList.toggle("bad", Boolean(blocked));
  if (blocked && state) {
    state.textContent = blocked;
  }
  return Boolean(blocked);
};

/** @param {HTMLButtonElement} button @param {Element | null} state @param {string} waiting */
const begin = (button, state, waiting) => {
  button.disabled = true;
  if (state) {
    state.textContent = waiting;
  }
};

/** @param {Element | null} state @param {Sending} options */
const attempt = async (state, { send, done, inline }) => {
  try {
    const result = await send();
    toast(result.message, false, result);
    if (done) {
      done(result);
    }
    return false;
  } catch (error) {
    return refused(error, state, inline);
  }
};

/** @param {HTMLButtonElement} button @param {Element | null} state @param {boolean} kept */
const settle = async (button, state, kept) => {
  button.disabled = false;
  if (state && !kept) {
    state.textContent = "";
  }
  await held.afterwards();
};

/** @param {HTMLFormElement} form @param {Sending} options */
export const sending = async (form, options) => {
  const state = form.querySelector(".state");
  const button = submitButton(form);
  // RequestSubmit() submits past a disabled button.
  if (button.disabled || blockedBy(state, options.problem)) {
    return;
  }
  begin(button, state, options.waiting);
  const kept = await attempt(state, options);
  await settle(button, state, kept);
};

/** @param {HTMLFormElement} form @param {Sending} options */
export const submits = (form, options) => {
  form.onsubmit = (event) => {
    event.preventDefault();
    return sending(form, options);
  };
};
