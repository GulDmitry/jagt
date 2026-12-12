/** @param {HTMLElement | SVGElement} node */
export const named = (node) => {
  const { action, verb, phase, place } = node.dataset;
  if (action) {
    return place ? `action:${action}.${place}` : `action:${action}`;
  }
  if (node.hasAttribute("data-select")) {
    return "select";
  }
  if (node.hasAttribute("data-back")) {
    return "back";
  }
  if (verb) {
    return `verb:${verb}`;
  }
  if (phase) {
    return "phase";
  }
  if (node.hasAttribute("data-flag")) {
    return "flag";
  }
  if (node.hasAttribute("data-order")) {
    return "order";
  }
  if (node.hasAttribute("data-clear")) {
    return "clear-filters";
  }
  if (node.id) {
    return `id:${node.id}`;
  }
  return node.classList.length ? `class:${node.classList[0]}` : null;
};

/** @param {string} name */
export const fitted = (name) =>
  name
    .toLowerCase()
    .replace(/[^a-z0-9:#._-]/g, "-")
    .replace(/^[^a-z0-9]+/, "")
    .slice(0, 48);
