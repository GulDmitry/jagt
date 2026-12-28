import { Artifacts, CodePane, Diff } from "./Reading.js";
import { History } from "./History.js";
import { Round } from "./Round.js";
import { Session } from "./Session.js";
import { html } from "./html.js";

/**
 * @typedef {import("./Pane.js").PaneCard} PaneCard
 * @typedef {import("./Pane.js").Reading} Reading
 * @typedef {import("./Pane.js").Shown} Shown
 */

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
      drafts=${card.drafts}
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
