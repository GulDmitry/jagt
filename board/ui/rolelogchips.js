import * as rolelog from "./rolelog.js";
import * as store from "../core/store.js";
import { make } from "../core/dom.js";
import { t } from "../core/i18n.js";

const roleLogs = /** @type {HTMLElement} */ (
  document.getElementById("role-logs")
);

/** @param {string} role */
const logChip = (role) => {
  const on = rolelog.open() === role;
  const node = make(
    "button",
    ["chip log", "chip log on"][Number(Boolean(on))],
    role,
  );
  node.dataset.role = role;
  node.setAttribute("aria-pressed", String(on));
  node.dataset.tip = t("header.role-log.tip", { role });
  return node;
};

roleLogs.onclick = (event) => {
  const chip = /** @type {HTMLElement} */ (event.target).closest("[data-role]");
  if (chip instanceof HTMLElement) {
    rolelog.toggle(chip.dataset.role ?? "");
  }
};

export const render = () => {
  roleLogs.replaceChildren(...store.roleLogs().map(logChip));
};
