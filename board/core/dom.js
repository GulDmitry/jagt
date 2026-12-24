/** @template {keyof HTMLElementTagNameMap} K @param {K} tag @param {string} [className] @param {string} [text] @param {...(Node | string)} children @returns {HTMLElementTagNameMap[K]} */
export const make = (tag, className, text = "", ...children) => {
  const node = document.createElement(tag);
  if (className) {
    node.className = className;
  }
  node.textContent = text;
  node.append(...children);
  return node;
};

/** @param {string | null} [className] @param {string} [text] */
export const span = (className, text = "") =>
  make("span", className || "", text);

/** @template {HTMLElement} [T=HTMLElement] @param {string} id @returns {T} */
export const byId = (id) => /** @type {T} */ (document.getElementById(id));

/** @template {HTMLElement | SVGElement} T @param {T} node @param {string} label @returns {T} */
export const named = (node, label) => {
  node.setAttribute("role", "img");
  node.setAttribute("aria-label", label);
  node.tabIndex = 0;
  return node;
};

// Only http(s) becomes an href: a `javascript:` one would run in the page that can deploy.
/** @param {string | null | undefined} href */
export const httpOnly = (href) => {
  if (/^https?:/iu.test(href || "")) {
    return href;
  }
  return null;
};

/** @param {string | null | undefined} href @param {string} text */
export const link = (href, text) => {
  const anchor = document.createElement("a");
  const safe = httpOnly(href);
  if (safe) {
    anchor.href = safe;
  }
  anchor.target = "_blank";
  anchor.rel = "noreferrer";
  anchor.textContent = text;
  return anchor;
};

/** @param {EventTarget | null} node @param {string} selector */
export const within = (node, selector) => {
  if (!(node instanceof Element)) {
    return null;
  }
  const found = node.closest(selector);
  if (found instanceof HTMLElement || found instanceof SVGElement) {
    return found;
  }
  return null;
};

/** @param {Event} event @param {string} selector */
export const closest = (event, selector) => within(event.target, selector);

/** @param {HTMLElement | null} node */
export const focusUnlessTyping = (node) => {
  if (node && !document.activeElement?.matches("input, textarea, select")) {
    node.focus();
  }
};

/** @param {HTMLFormElement} form */
export const submitButton = (form) => {
  const button = form.querySelector("button[type=submit]");
  if (!(button instanceof HTMLButtonElement)) {
    throw new Error("no submit button");
  }
  return button;
};

/** @param {HTMLFormElement} form @param {string} name */
export const fieldOf = (form, name) => {
  const field = form.elements.namedItem(name);
  if (!(field instanceof HTMLInputElement)) {
    throw new Error(`no input ${name}`);
  }
  return field;
};
