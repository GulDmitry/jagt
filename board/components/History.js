import { endsOf, foldRuns, passOf } from "./historyfacts.js";
import { html, when } from "./html.js";
import { originLabel } from "../core/format.js";
import { stamp } from "../core/time.js";
import { t } from "../core/i18n.js";

const NONE = 0;
const SINGLE = 1;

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

/** @param {{ run: import("./historyfacts.js").Run, now: number }} props */
const Run = ({ run, now }) => {
  const [first, last] = endsOf(run);
  return html`<li>
    <details>
      <summary>
        <span class="age"
          >${t("history.span", {
            from: stamp(first.at, now),
            to: stamp(last.at, now),
          })}</span
        >
        ${t("history.run", {
          count: run.count,
          steps: passOf(run)
            .map((step) => step.label)
            .join(" → "),
        })}
      </summary>
      <ol>
        ${[...run.steps]
          .reverse()
          .map((step) => html`<${Entry} step=${step} now=${now} />`)}
      </ol>
    </details>
  </li>`;
};

/** @param {{ run: import("./historyfacts.js").Run, now: number }} props */
const Row = ({ run, now }) => {
  if (run.count > SINGLE) {
    return html`<${Run} run=${run} now=${now} />`;
  }
  return html`<${Entry} step=${run.steps[NONE]} now=${now} />`;
};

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
      ${foldRuns(/** @type {Step[]} */ (task.history)).map(
        (run) => html`<${Row} run=${run} now=${now} />`,
      )}
    </ol>
  </section>`;
