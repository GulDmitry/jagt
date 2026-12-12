import { html, when } from "./html.js";
import { sessionVerbs } from "./panefacts.js";
import { t } from "../core/i18n.js";

/**
 * @typedef {import("./Pane.js").CardTask} CardTask
 * @typedef {import("./Pane.js").Window} Window
 */

const KEYS = [
  ["ESCAPE", "Esc"],
  ["UP", "↑"],
  ["DOWN", "↓"],
  ["LEFT", "←"],
  ["RIGHT", "→"],
  ["TAB", "Tab"],
  ["SPACE", "Space"],
  ["ENTER", "Enter"],
  ..."123456789".split("").map((digit) => [`DIGIT_${digit}`, digit]),
  ["CTRL_C", "^C"],
  ["CTRL_U", "^U"],
];

/** @param {{ shown: Window }} props */
const Windows = ({ shown }) =>
  html`<div class="keys windows" role="group" aria-label=${t("windows.label")}>
    <button data-window="" aria-pressed=${!shown.name}>
      ${t("windows.task")}</button
    >${
      /** @type {string[]} */ (shown.names).map(
        (name) =>
          html`<button data-window=${name} aria-pressed=${shown.name === name}>
            ${name}
          </button>`,
      )
    }
  </div>`;

/** @param {{ shown: Window | null }} props */
const Screen = ({ shown }) => {
  if (shown === null) {
    return t("reading");
  }
  if (shown.held) {
    return shown.shown;
  }
  return t("pane.no-window");
};

/** @param {{ task: CardTask }} props */
const Keys = ({ task }) =>
  html`<div class="keys" role="group" aria-label=${t("keys.session")}>
    ${KEYS.map(
      ([name, cap]) =>
        html`<button data-press=${name} data-task=${task.id}>${cap}</button>`,
    )}
    ${sessionVerbs(task).map(
      (action) =>
        html`<button
          data-action=${action.id}
          data-task=${task.id}
          data-tip=${action.hint}
        >
          ${action.label}
        </button>`,
    )}
  </div>`;

/** @param {{ task: CardTask, shown: Window | null }} props */
const Display = ({ task, shown }) => {
  if (shown?.Terminal) {
    return html`<${shown.Terminal} task=${task.id} name=${shown.name} />`;
  }
  return html`<pre class="screen"><${Screen} shown=${shown} /></pre>`;
};

/** @param {{ task: CardTask, shown: Window | null }} props */
export const Session = ({ task, shown }) =>
  html`<section
    class="session"
    role="tabpanel"
    id="panel-session"
    aria-labelledby="tab-session"
  >
    ${when(shown?.names?.length, html`<${Windows} shown=${shown} />`)}
    <${Display} task=${task} shown=${shown} />
    ${when(!shown?.name, html`<${Keys} task=${task} />`)}
  </section>`;
