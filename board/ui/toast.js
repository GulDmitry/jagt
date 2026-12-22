import { make } from "../core/dom.js";
import { now } from "../core/clock.js";
import { t } from "../core/i18n.js";
import { withSeconds } from "../core/time.js";

const ERROR_MS = 12000;
const INFO_MS = 7000;

const toasts = /** @type {HTMLElement} */ (document.getElementById("toasts"));
const opener = /** @type {HTMLElement} */ (document.getElementById("show-log"));
/** @type {string[]} */
const messages = [];

export const sessionLog = () => messages.join("\n");

/** @param {() => void} open */
export const showLog = (open) => {
  opener.onclick = open;
};

/** @param {string} message @param {boolean} [isError] */
export const toast = (message, isError) => {
  messages.push(
    `${withSeconds(now())} ${["INFO", "ERROR"][Number(Boolean(isError))]} ${message}`,
  );
  opener.hidden = false;
  opener.dataset.tip = t("toast.log.tip", { message });

  const dismiss = Object.assign(
    make("button", ["toast", "toast error"][Number(Boolean(isError))], message),
    { type: "button" },
  );
  const node = make("div", "", "", dismiss);
  if (isError) {
    node.setAttribute("role", "alert");
  }
  dismiss.onclick = () => node.remove();
  toasts.append(node);
  setTimeout(
    () => node.remove(),
    [INFO_MS, ERROR_MS][Number(Boolean(isError))],
  );
};
