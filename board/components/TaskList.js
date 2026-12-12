import { badgeClass, marked, statusClass } from "./facts.js";
import { html, when } from "./html.js";
import { pickFacts, quickClass, rowClass, stoppedLine } from "./rows.js";
import { duration } from "../core/format.js";
import { t } from "../core/i18n.js";

export { grouped } from "./rows.js";

/**
 * @typedef {import("../core/store.js").Task} CardTask
 * @typedef {import("../core/store.js").Action} Action
 * @typedef {import("./rows.js").Group} Group
 */

/** @param {{ task: CardTask }} props */
const Badge = ({ task }) =>
  html`<span class=${badgeClass(task)}>${task.ask}</span>`;

/** @param {{ task: CardTask, stopped: string | null, project?: boolean, now: number }} props */
const RowFacts = ({ task, stopped, project, now }) =>
  html`<span class="row-line row-facts">
    <span class=${statusClass(task, stopped)} data-tip=${stopped || null}
      >${task.statusLabel}${" "}
      <span class="age">${duration(now - task.statusSince)}</span></span
    >
    ${when(project, html`<span>${task.project}</span>`)}
    ${when(
      marked(task),
      html`<span
        class=${`checks ${task.pipeline.toLowerCase()}`}
        aria-hidden="true"
      ></span>`,
    )}
  </span>`;

/** @param {{ task: CardTask, selected: boolean, changed: boolean, stopped: string | null, project?: boolean, now: number }} props */
const Pick = ({ task, selected, changed, stopped, project, now }) =>
  html`<button
    class="pick"
    data-select=${task.id}
    aria-current=${when(selected, "true", null)}
    tabindex=${when(selected, "0", "-1")}
    aria-description=${pickFacts(task, changed, stopped)}
  >
    <span class="row-line">
      <span class="alias">${task.alias || "-"}</span>
      <span class=${when(changed, "row-title changed", "row-title")}
        >${task.title || task.id}</span
      >
      ${when(task.ask, html`<${Badge} task=${task} />`)}
    </span>
    <${RowFacts}
      task=${task}
      stopped=${stopped}
      project=${project}
      now=${now}
    />
  </button>`;

/** @param {{ task: CardTask, quick: Action, selected: boolean }} props */
const QuickVerb = ({ task, quick, selected }) =>
  html`<button
    class=${quickClass(quick)}
    data-task=${task.id}
    data-action=${quick.id}
    data-place="row"
    tabindex=${when(selected, "0", "-1")}
    aria-label=${`${quick.label} ${task.alias || task.id}`}
    data-tip=${quick.hint}
  >
    <svg
      width="16"
      height="16"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="2"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
    >
      <rect x="3" y="4" width="18" height="16" rx="2"></rect>
      <path d="M7 9l3 3-3 3M13 15h4"></path>
    </svg>
  </button>`;

/** @param {{ task: CardTask, selected: boolean, changed: boolean, project?: boolean, now: number }} props */
const Row = ({ task, selected, changed, project, now }) => {
  const quick = (task.actions || []).find((action) => action.onRow);
  return html`<div class=${rowClass(task, selected)} data-row=${task.id}>
    <${Pick}
      task=${task}
      selected=${selected}
      changed=${changed}
      stopped=${stoppedLine(task, now)}
      project=${project}
      now=${now}
    />
    ${when(
      quick,
      html`<${QuickVerb} task=${task} quick=${quick} selected=${selected} />`,
    )}
  </div>`;
};

/** @param {Group & { selected?: string | null, changed: (task: CardTask) => boolean, now: number }} props */
const Group = ({ name, kind, tasks, named, selected, changed, now }) =>
  html`<section class=${`group ${kind}`} aria-label=${name}>
    ${when(
      name,
      html`<h2 class="group-head">
        ${name} <span class="count">${tasks.length}</span>
      </h2>`,
    )}
    ${tasks.map(
      (task) =>
        html`<${Row}
          key=${task.id}
          task=${task}
          selected=${task.id === selected}
          changed=${changed(task)}
          project=${named}
          now=${now}
        />`,
    )}
  </section>`;

/** @param {{ groups: Group[], selected?: string | null, changed: (task: CardTask) => boolean, now: number, keys?: string }} props */
export const TaskList = ({ groups, selected, changed, now, keys }) =>
  html`<nav id="tasks" aria-label=${t("list.label")}>
    ${groups.map(
      (group) =>
        html`<${Group}
          key=${group.kind + group.name}
          ...${group}
          selected=${selected}
          changed=${changed}
          now=${now}
        />`,
    )}${when(keys, html`<p class="keys">${keys}</p>`)}
  </nav>`;
