import { choice } from "./choice.js";
import { make } from "../core/dom.js";
import { t } from "../core/i18n.js";

/** @typedef {{ key: string, section: string, kind: string, options: string[], fallback: string | null, restart: boolean }} Setting */
/** @typedef {{ setting: Setting, value: unknown }} View */

/** @param {string} key */
export const labelOf = (key) => t(`settings.key.${key}`);

/** @param {unknown} value */
const unset = (value) => (value ?? null) === null;

/** @param {unknown} value */
const textOf = (value) => {
  if (Array.isArray(value)) {
    return value.join(", ");
  }
  return String(value ?? "");
};

/** @param {Setting} setting @param {unknown} value */
const control = (setting, value) => {
  if (setting.kind === "BOOLEAN") {
    const box = Object.assign(document.createElement("input"), {
      checked: value === true || (unset(value) && setting.fallback === "true"),
      type: "checkbox",
    });
    box.setAttribute("role", "switch");
    return box;
  }
  return Object.assign(document.createElement("input"), {
    min: "0",
    placeholder: setting.fallback ?? "",
    type: ["text", "number"][Number(Boolean(setting.kind === "INTEGER"))],
    value: textOf(value),
  });
};

/** @param {Setting} setting @param {HTMLInputElement} field */
const valueOf = (setting, field) => {
  if (setting.kind === "BOOLEAN") {
    return field.checked;
  }
  if (setting.kind === "INTEGER") {
    return Number(field.value);
  }
  if (setting.kind === "LIST") {
    return field.value
      .split(",")
      .map((item) => item.trim())
      .filter(Boolean);
  }
  return field.value;
};

/** @param {Setting} setting @param {unknown} value */
const namesRow = (setting, value) => {
  let names = [];
  if (Array.isArray(value)) {
    names = value;
  }
  const line = make(
    "div",
    "field",
    "",
    make("span", "", labelOf(setting.key)),
    make("span", "text", names.join(", ") || t("settings.none")),
  );
  line.dataset.key = setting.key;
  return line;
};

/** @typedef {(setting: Setting, value: unknown) => void} Change */
/** @typedef {(change: Change, view: View, name: HTMLElement, hint: HTMLElement) => HTMLElement} Line */

/** @type {Line} */
const choiceLine = (change, { setting, value }, name, hint) =>
  make(
    "div",
    "field",
    "",
    name,
    choice(
      setting.key,
      setting.options.map((option) => ({ label: option, value: option })),
      String(value ?? ""),
      (picked) => change(setting, picked),
    ),
    hint,
  );

/** @type {Line} */
const fieldLine = (change, { setting, value }, name, hint) => {
  const field = /** @type {HTMLInputElement} */ (control(setting, value));
  field.onchange = () => change(setting, valueOf(setting, field));
  return make("label", "field", "", name, field, hint);
};

/** @param {View} view */
const hintFor = ({ setting, value }) => {
  const keys = ["settings.set", "settings.default", "settings.required"];
  const required = unset(value) && setting.kind === "CHOICE";
  return make(
    "small",
    "hint",
    t(keys[Number(unset(value)) + Number(required)]),
  );
};

/** @param {Change} change */
export const row =
  (change) =>
  /** @param {View} view */
  (view) => {
    const { setting, value } = view;
    if (setting.kind === "NAMES") {
      return namesRow(setting, value);
    }
    /** @type {Line} */
    let build = fieldLine;
    if (setting.kind === "CHOICE") {
      build = choiceLine;
    }
    const line = build(
      change,
      view,
      make("span", "", labelOf(setting.key)),
      hintFor(view),
    );
    line.dataset.key = setting.key;
    return line;
  };
