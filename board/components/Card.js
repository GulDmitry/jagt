import {
  badgeClass,
  badgeTip,
  bothNames,
  detailClass,
  flagTexts,
  shaParts,
  titleLines,
} from "./cardfacts.js";
import { html, when } from "./html.js";
import { Actions } from "./Verbs.js";
import { Meta } from "./Meta.js";
import { httpOnly } from "../core/dom.js";

/**
 * @typedef {import("../core/store.js").CardTask} CardTask
 */

/** @param {{ taskId: string, on: boolean }} props */
const Flag = ({ taskId, on }) => {
  const { label, tip } = flagTexts();
  return html`<button
    class="flag"
    data-flag=${taskId}
    aria-pressed=${String(on)}
    aria-label=${label}
    data-tip=${tip}
  >
    ${when(on, "⚑", "⚐")}
  </button>`;
};

/** @param {{ task: CardTask }} props */
const CardTop = ({ task }) => {
  const id = when(
    task.ticketUrl,
    html`<a
      href=${httpOnly(task.ticketUrl)}
      target="_blank"
      rel="noreferrer"
      class="id"
      >${task.id}</a
    >`,
    html`<span class="id">${task.id}</span>`,
  );
  const planWaits = task.status === "PLAN_PENDING";
  const badge = when(
    task.ask,
    html`<${when(planWaits, "button", "span")}
      class=${badgeClass(task)}
      data-tip=${badgeTip(task)}
      data-task=${when(planWaits, task.id, null)}
      data-file=${when(planWaits, "plan.md", null)}
      tabindex="0"
      >${task.ask}<//
    >`,
  );
  return html`<div class="card-top">
    <span class="alias">${task.alias || "-"}</span>
    ${id} ${badge}
  </div>`;
};

/** @param {{ task: CardTask, flagged: boolean }} props */
const Heading = ({ task, flagged }) =>
  html`<div class="heading">
    <${Flag} taskId=${task.id} on=${flagged} />
    <div class="title" data-tip=${titleLines(task).join("\n") || null}>
      ${task.title || ""}
    </div>
  </div>`;

/** @param {{ text: string }} props */
const Question = ({ text }) =>
  shaParts(text).map(({ full, text: part }) =>
    when(full, html`<span data-tip=${full}>${part}</span>`, part),
  );

/** @param {{ task: CardTask, manyProjects: boolean, flagged: boolean, blocked: Set<string>, quiet?: Map<string, string>, now: number, below?: unknown }} props */
export const Card = ({
  task,
  manyProjects,
  flagged,
  blocked,
  quiet = new Map(),
  now,
  below = null,
}) => {
  const owner = task.owner.toLowerCase();
  const detail = when(
    task.detail,
    html`<div class=${detailClass(task)}>
      <${Question} text=${task.detail} />
    </div>`,
  );
  return html`<article
    class=${when(task.attention === "OPTIONAL", `${owner} optional`, owner)}
    aria-label=${bothNames(task)}
    data-task=${task.id}
  >
    <${CardTop} task=${task} />
    <${Heading} task=${task} flagged=${flagged} />
    <${Meta} task=${task} manyProjects=${manyProjects} now=${now} />
    ${detail} ${below}
    <${Actions} task=${task} blocked=${blocked} quiet=${quiet} />
  </article>`;
};
