import {
  NEWEST,
  actionRows,
  overflowRows,
  overflowTip,
  verbClass,
} from "./cardfacts.js";
import { html, when } from "./html.js";
import { t } from "../core/i18n.js";

/**
 * @typedef {import("../core/store.js").CardTask} CardTask
 * @typedef {import("../core/store.js").Action} Action
 * @typedef {{ task: CardTask, blocked: Set<string>, quiet: Map<string, string> }} Ctx
 */

/** @param {Ctx & { action: Action }} props */
const Button = ({ task, action, blocked, quiet }) => {
  const said = quiet.get(action.id);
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

/** @param {Ctx & { items: { action: Action }[], group?: string, children?: unknown }} props */
const Row = ({ items, group, children, ...ctx }) =>
  html`<div class="actions" data-group=${group}>
    ${items.map(({ action }) => html`<${Button} ...${ctx} action=${action} />`)}
    ${children}
  </div>`;

/** @param {Ctx} ctx */
const Overflow = (ctx) =>
  html`<details class="overflow">
    <summary aria-label=${t("card.overflow")} data-tip=${overflowTip(ctx.task)}>
      ⋯
    </summary>
    <div class="overflow-menu">
      ${overflowRows(ctx.task).map((row) => html`<${Row} ...${ctx} ...${row} />`)}
    </div>
  </details>`;

/** @param {Ctx} ctx */
export const Actions = (ctx) => {
  const rows = actionRows(ctx.task);
  const more = when(
    overflowRows(ctx.task).length,
    html`<${Overflow} ...${ctx} />`,
  );
  if (!rows.length) {
    return when(
      more,
      html`<div class="actions" data-group="overflow">${more}</div>`,
    );
  }
  return rows.map(
    (row) =>
      html`<${Row} ...${ctx} ...${row}
        >${when(row === rows.at(NEWEST), more)}<//
      >`,
  );
};
