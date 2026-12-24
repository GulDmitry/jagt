import { html, when } from "./html.js";
import { marked, statusClass } from "./facts.js";
import { duration } from "../core/format.js";
import { tip } from "./rows.js";

/** @param {{ task: import("../core/store.js").Task, stopped: string | null, project?: boolean, now: number }} props */
export const RowFacts = ({ task, stopped, project, now }) =>
  html`<span class="row-line row-facts">
    <span
      class=${statusClass(task, stopped)}
      data-tip=${tip(task, stopped) || null}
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
    ${when(
      task.activity,
      html`<span
        class="row-activity"
        data-tip=${task.activity}
        aria-hidden="true"
        >${task.activity}</span
      >`,
    )}
  </span>`;
