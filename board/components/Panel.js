import { Artifacts, Diff, Round } from "./Reading.js";
import { html, when } from "./html.js";
import { History } from "./History.js";
import { Session } from "./Session.js";
import { t } from "../core/i18n.js";

/**
 * @typedef {import("./Pane.js").CardTask} CardTask
 * @typedef {import("./Pane.js").PaneCard} PaneCard
 * @typedef {import("./Pane.js").Reading} Reading
 * @typedef {import("./Pane.js").Shown} Shown
 */

/** @param {{ task: CardTask, named: string | null | undefined, line: string | undefined, off: boolean, canRun: boolean }} props */
export const Dock = ({ task, named, line, off, canRun }) =>
  html`<div class="dock">
    ${line && html`<div class="peek muted">${line}</div>`}
    <form class="say" data-say=${task.id} data-window=${named || null}>
      <input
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

/** @param {{ task: CardTask, shown: Reading | null }} props */
const CodePane = ({ task, shown }) => {
  if (shown?.Code) {
    return html`<${shown.Code} key=${task.id} task=${task} />`;
  }
  return html`<p class=${when(shown, "detail problem", "muted")}>
    ${when(shown, shown?.failure, t("reading"))}
  </p>`;
};

/** @type {Record<string, (card: PaneCard, shown: Shown) => unknown>} */
const BODIES = {
  artifacts: (card, shown) =>
    html`<${Artifacts} task=${card.task} shown=${shown} />`,
  code: (card, shown) => html`<${CodePane} task=${card.task} shown=${shown} />`,
  diff: (card, shown) => html`<${Diff} shown=${shown} />`,
  round: (card, shown) =>
    html`<${Round}
      shown=${shown}
      offered=${card.offers.some((offer) => offer.part === "round")}
    />`,
  session: (card, shown) =>
    html`<${Session} task=${card.task} shown=${shown} />`,
};

/** @param {{ card: PaneCard, tab: string, shown: Shown }} props */
export const Panel = ({ card, tab, shown }) => {
  if (Object.hasOwn(BODIES, tab)) {
    return BODIES[tab](card, shown);
  }
  return html`<${History} task=${card.task} now=${card.now} />`;
};
