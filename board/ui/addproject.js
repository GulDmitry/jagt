import { clear, read, watchPath } from "./projectcheck.js";
import { api } from "../core/api.js";
import { save } from "./projectsave.js";
import { submitButton } from "../core/dom.js";
import { t } from "../core/i18n.js";

const dialog = /** @type {HTMLDialogElement} */ (
  document.getElementById("project-dialog")
);
const form = /** @type {HTMLFormElement} */ (
  document.getElementById("project-form")
);
const path = /** @type {HTMLInputElement} */ (
  document.getElementById("project-path")
);
/** @type {{ editing: string | null }} */
const state = {
  editing: null,
};

/** @param {string | null} key */
const titled = (key) => {
  const title = /** @type {HTMLElement} */ (
    document.getElementById("project-title")
  );
  let submitKey = "project.submit.save";
  if (key) {
    title.textContent = t("project.edit", { key });
  } else {
    title.textContent = t("project.add");
    submitKey = "project.add-submit";
  }
  submitButton(form).textContent = t(submitKey);
};

/** @param {string | null} [key] */
const reset = (key = null) => {
  form.reset();
  form
    .querySelectorAll("[data-typed]")
    .forEach((field) => field.removeAttribute("data-typed"));
  clear();
  state.editing = key;
  titled(key);
  /** @type {HTMLInputElement} */ (
    document.getElementById("project-key")
  ).readOnly = Boolean(key);
};

export const open = () => {
  if (!dialog.open) {
    dialog.showModal();
  }
  path.focus();
};

/** @param {string} key */
const edit = async (key) => {
  const entry = await api(`/api/projects/${encodeURIComponent(key)}`);
  reset(key);
  Object.entries({
    ...entry,
    humanPaths: entry.humanPaths.join(", "),
    labels: entry.labels.join(", "),
    verify: entry.verifyCommand.join(" "),
  }).forEach(([name, value]) => {
    const field = form.elements.namedItem(name);
    if (field instanceof HTMLElement) {
      Object.assign(field, { value: value || "" }).dataset.typed = "true";
    }
  });
  open();
  read();
};

/** @param {string} argument */
export const argued = async (argument) => {
  const key = /^edit\s+(?<key>\S+)$/u.exec(argument.trim())?.groups?.key;
  if (key) {
    await edit(key);
  }
  return Boolean(key);
};

form.addEventListener("input", (event) => {
  if (event.target instanceof HTMLElement && event.target !== path) {
    event.target.dataset.typed = "true";
  }
});

document.addEventListener("project-form", (event) => {
  let key = null;
  if (event instanceof CustomEvent) {
    key = event.detail?.key;
  }
  if (key) {
    edit(key);
  } else {
    open();
  }
});

watchPath(() => state.editing);
save({ done: () => dialog.close(), editing: () => state.editing });

/** @type {HTMLElement} */ (document.getElementById("close-project")).onclick =
  () => dialog.close();
dialog.addEventListener("close", () => reset());
