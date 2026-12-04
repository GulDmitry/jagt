import {
  actionRows,
  badgeClass,
  badgeTip,
  detailClass,
  flagTexts,
  titleLines,
  verbClass,
} from "./cardfacts.js";
import { html, when } from "./html.js";
import { Meta } from "./Meta.js";
import { bothNames } from "../core/format.js";
import { httpOnly } from "../core/dom.js";

/**
 * @typedef {import("../core/store.js").CardTask} CardTask
 * @typedef {import("../core/store.js").Action} Action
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

/** @param {{ task: CardTask, action: Action, blocked: Set<string>, said?: string }} props */
const Button = ({ task, action, blocked, said }) => {
  const asked = typeof said === "string";
  return html`<button
    class=${verbClass(action, asked)}
    data-tip=${when(asked, `${action.hint}\n${said}`, action.hint)}
    data-task=${task.id}
    data-action=${action.id}
    disabled=${blocked.has(action.id)}
    data-key=${action.key || null}
    aria-label=${when(action.key, action.label, null)}
  >
    ${action.label}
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

/** @param {{ task: CardTask, blocked: Set<string>, quiet: Map<string, string> }} props */
const Actions = ({ task, blocked, quiet }) =>
  actionRows(task).map(
    ({ group, items }) =>
      html`<div class="actions" data-group=${group}>
        ${items.map(
          ({ action }) =>
            html`<${Button}
              task=${task}
              action=${action}
              blocked=${blocked}
              said=${quiet.get(action.id)}
            />`,
        )}
      </div>`,
  );

/** @param {{ task: CardTask, manyProjects: boolean, flagged: boolean, blocked: Set<string>, quiet?: Map<string, string>, now: number }} props */
export const Card = ({
  task,
  manyProjects,
  flagged,
  blocked,
  quiet = new Map(),
  now,
}) => {
  const owner = task.owner.toLowerCase();
  const detail = when(
    task.detail,
    html`<div class=${detailClass(task)}>${task.detail}</div>`,
  );
  return html`<article
    class=${when(task.attention === "OPTIONAL", `${owner} optional`, owner)}
    aria-label=${bothNames(task)}
    data-task=${task.id}
  >
    <${CardTop} task=${task} />
    <${Heading} task=${task} flagged=${flagged} />
    <${Meta} task=${task} manyProjects=${manyProjects} now=${now} />
    ${detail}
    <${Actions} task=${task} blocked=${blocked} quiet=${quiet} />
  </article>`;
};
