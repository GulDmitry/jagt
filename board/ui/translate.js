import { current, t } from "../core/i18n.js";

const PREFIX = "data-t-";

/** @param {string} name */
const attributeFor = (name) => {
  if (name === "data-t-tip") {
    return "data-tip";
  }
  return name.slice(PREFIX.length);
};

document.documentElement.lang = current();
document.querySelectorAll("*").forEach((node) =>
  [...node.attributes].forEach(({ name, value }) => {
    if (name === "data-t") {
      node.textContent = t(value);
    } else if (name.startsWith(PREFIX)) {
      node.setAttribute(attributeFor(name), t(value));
    }
  }),
);
