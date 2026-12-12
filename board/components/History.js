import { html, when } from "./html.js";
import { originLabel } from "../core/format.js";
import { stamp } from "../core/time.js";
import { t } from "../core/i18n.js";

/** @param {{ step: import("../core/store.js").Step, now: number }} props */
const Entry = ({ step, now }) =>
  html`<li data-tip=${step.why || null} tabindex=${when(step.why, "0", null)}>
    <span class="age">${stamp(step.at, now)}</span>
    ${step.label}${when(
      step.origin,
      html` <span class="muted">${originLabel(step)}</span>`,
    )}
  </li>`;

/** @typedef {import("../core/store.js").Step} Step */

/** @param {{ task: import("../core/store.js").Task, now: number }} props */
export const History = ({ task, now }) =>
  html`<section
    class="history"
    role="tabpanel"
    id="panel-overview"
    aria-labelledby="tab-overview"
  >
    <h2 class="group-head">${t("pane.history")}</h2>
    <ol>
      ${[.../** @type {Step[]} */ (task.history)]
        .reverse()
        .map((step) => html`<${Entry} step=${step} now=${now} />`)}
    </ol>
  </section>`;
