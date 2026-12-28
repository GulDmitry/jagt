import { html, when } from "./html.js";
import { Card } from "./Card.js";
import { Dock } from "./Dock.js";
import { Panel } from "./Panel.js";
import { t } from "../core/i18n.js";

export const TABS = [
  { id: "overview", label: t("tab.overview") },
  { id: "round", label: t("tab.round") },
  { id: "artifacts", label: t("tab.artifacts") },
  { id: "code", label: t("tab.code") },
  { id: "diff", label: t("tab.diff") },
  { id: "session", label: t("tab.session") },
];

/**
 * @typedef {{ task: CardTask, manyProjects: boolean, flagged: boolean, blocked: Set<string>, quiet?: Map<string, string>, now: number }} CardProps
 * @typedef {CardProps & { offers: { part?: string }[], drafts?: import("./Round.js").Drafts }} PaneCard
 * @typedef {{ name?: string | null, names?: string[], held?: boolean, shown?: string, Terminal?: import("preact").FunctionComponent<{ task: string, name: string | null | undefined }> }} Window
 * @typedef {{ Code?: import("preact").FunctionComponent<{ task: CardTask }>, failure?: string }} Reading
 * @typedef {import("./Reading.js").Doc} Doc
 * @typedef {import("./Reading.js").DiffRepo} DiffRepo
 * @typedef {null | string | DiffRepo[] | Doc | Window | Reading} Shown
 * @typedef {{ held?: boolean, line?: string }} Peek
 */

/** @param {{ one: { id: string, label: string }, tab: string, fresh: boolean }} props */
const Tab = ({ one, tab, fresh }) =>
  html`<button
    role="tab"
    data-tab=${one.id}
    id=${`tab-${one.id}`}
    aria-selected=${String(one.id === tab)}
    aria-controls=${when(one.id === tab, `panel-${one.id}`, null)}
  >
    ${one.label}${when(
      one.id === "round" && fresh,
      html` <span class="badge required">${t("tab.round.new")}</span>`,
    )}
  </button>`;

/** @param {{ card: PaneCard, tab: string, shown: Shown, peek?: Peek, fresh?: boolean }} props */
export const Pane = ({ card, tab, shown, peek = {}, fresh = false }) => {
  const dock = html`<${Dock}
    key=${card.task.id}
    card=${card}
    tab=${tab}
    shown=${/** @type {Window | null} */ (shown)}
    peek=${peek}
  />`;
  const asking = Boolean(card.task.asking);
  return html`<section id="pane" aria-label=${t("pane.label")}>
    <button class="back" data-back="">${t("pane.back")}</button>
    <${Card} key=${card.task.id} ...${card} below=${when(asking, dock)} />
    <div role="tablist" class="tabs">
      ${TABS.map((one) => html`<${Tab} one=${one} tab=${tab} fresh=${fresh} />`)}
    </div>
    <${Panel} card=${card} tab=${tab} shown=${shown} />
    ${when(!asking, dock)}
  </section>`;
};
