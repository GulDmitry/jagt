const NONE = 0;
const MAX_NAME = 48;

/** @typedef {HTMLElement | SVGElement} Control */

/** @param {Control} node */
const actionName = ({ dataset: { action, place } }) => {
  if (!action) {
    return null;
  }
  if (place) {
    return `action:${action}.${place}`;
  }
  return `action:${action}`;
};

/**
 * @param {string} attribute
 * @param {string} name
 */
const marked = (attribute, name) => (/** @type {Control} */ node) => {
  if (node.hasAttribute(attribute)) {
    return name;
  }
  return null;
};

/** @param {Control} node */
const verbName = ({ dataset: { verb } }) => {
  if (verb) {
    return `verb:${verb}`;
  }
  return null;
};

/** @param {Control} node */
const phaseName = ({ dataset: { phase } }) => {
  if (phase) {
    return "phase";
  }
  return null;
};

/** @param {Control} node */
const idName = ({ id }) => {
  if (id) {
    return `id:${id}`;
  }
  return null;
};

/** @param {Control} node */
const className = ({ classList }) => {
  const [first] = classList;
  if (first) {
    return `class:${first}`;
  }
  return null;
};

const rules = [
  actionName,
  marked("data-select", "select"),
  marked("data-back", "back"),
  verbName,
  phaseName,
  marked("data-flag", "flag"),
  marked("data-order", "order"),
  marked("data-clear", "clear-filters"),
  idName,
  className,
];

/** @param {Control} node */
export const named = (node) =>
  rules.map((rule) => rule(node)).find(Boolean) ?? null;

/** @param {string} name */
export const fitted = (name) =>
  name
    .toLowerCase()
    .replace(/[^a-z0-9:#._-]/gu, "-")
    .replace(/^[^a-z0-9]+/u, "")
    .slice(NONE, MAX_NAME);
