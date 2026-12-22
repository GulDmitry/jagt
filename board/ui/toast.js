import { href, label } from "../core/tasklink.js";
import { make } from "../core/dom.js";
import { now } from "../core/clock.js";
import { t } from "../core/i18n.js";
import { withSeconds } from "../core/time.js";

const ERROR_MS = 12000;
const INFO_MS = 7000;

const toasts = /** @type {HTMLElement} */ (document.getElementById("toasts"));
const opener = /** @type {HTMLElement} */ (document.getElementById("show-log"));
/** @typedef {import("../core/tasklink.js").About} About */
/** @type {{ time: string, level: string, message: string, about: About | null }[]} */
const rows = [];

export const sessionRows = () => rows;

/** @param {() => void} open */
export const showLog = (open) => {
  opener.onclick = open;
};

/** @param {About | undefined} about */
const linkTo = (about) => {
  if (!about?.task) {
    return [];
  }
  return [
    Object.assign(make("a", "task-link", label(about)), {
      href: href(about.task),
      target: "_blank",
    }),
  ];
};

/** @param {string} message @param {boolean} [isError] @param {About} [about] */
export const toast = (message, isError, about) => {
  rows.push({
    about: about ?? null,
    level: ["INFO", "ERROR"][Number(Boolean(isError))],
    message,
    time: withSeconds(now()),
  });
  opener.hidden = false;
  opener.dataset.tip = t("toast.log.tip", { message });

  const dismiss = Object.assign(
    make("button", ["toast", "toast error"][Number(Boolean(isError))], message),
    { type: "button" },
  );
  const node = make("div", "", "", dismiss, ...linkTo(about));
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
