import { dockOf, optionsOf } from "./panefacts.js";
import { html, when } from "./html.js";
import { focusUnlessTyping } from "../core/dom.js";
import { t } from "../core/i18n.js";

/**
 * @typedef {import("../core/store.js").CardTask} CardTask
 * @typedef {import("./Pane.js").PaneCard} PaneCard
 * @typedef {import("./Pane.js").Window} Window
 * @typedef {import("./Pane.js").Peek} Peek
 */

/** @param {{ task: CardTask }} props */
const Options = ({ task }) =>
  html`<div class="options" role="group" aria-label=${t("say.options")}>
    ${optionsOf(task).map(
      ({ picked, text }) =>
        html`<button
          type="button"
          class=${when(picked, "primary", null)}
          data-answer=${text}
          data-tip=${when(picked, t("say.pick"), null)}
        >
          ${text}
        </button>`,
    )}
  </div>`;

/** @param {{ card: PaneCard, tab: string, shown: Window | null, peek: Peek }} props */
export const Dock = ({ card, tab, shown, peek }) => {
  const { task } = card;
  const { canRun, line, named, off, under } = dockOf(tab, card, shown, peek);
  return html`<div class=${when(under, "dock under", "dock")}>
    ${line && html`<div class="peek muted">${line}</div>`}
    ${when(under && task.options?.length, html`<${Options} task=${task} />`)}
    <form class="say" data-say=${task.id} data-window=${named || null}>
      <input
        ref=${when(under, focusUnlessTyping, null)}
        name="line"
        aria-label=${t("say.label")}
        placeholder=${t(when(off, "say.none", "say.label"))}
        autocomplete="off"
        disabled=${off}
        required
      />
      <button type="submit" disabled=${off}>${t("say.send")}</button>
      ${
        canRun &&
        html`<button type="submit" data-run="" disabled=${off}>
          ${t("say.run")}
        </button>`
      }
    </form>
  </div>`;
};
