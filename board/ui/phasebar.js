import * as filters from "./filters.js";
import * as order from "./order.js";
import * as store from "../core/store.js";
import { clearLabel, emptyFacts, orderFacts, segments } from "./phasefacts.js";
import { closest, make, span } from "../core/dom.js";

const phaseBar = /** @type {HTMLElement} */ (document.getElementById("phases"));

/** @param {ReturnType<typeof segments>[number]} one @param {number} index */
const segmentNodes = (one, index) => {
  const segment = make(
    "button",
    one.className,
    `${one.label} `,
    span("count", String(one.held)),
  );
  segment.disabled = !one.held;
  segment.dataset.phase = one.phase;
  segment.setAttribute("aria-pressed", String(one.pressed));
  segment.dataset.tip = one.tip;
  if (!index) {
    return [segment];
  }
  return [span("sep", " · "), segment];
};

const tailNodes = () => {
  const facts = orderFacts(order.holds());
  const sort = make("button", "order", facts.label);
  sort.dataset.order = "";
  sort.dataset.tip = facts.tip;
  const nodes = [span("sep", " · "), sort];
  if (filters.on()) {
    const clear = make("button", "clear-filters", clearLabel(filters.on()));
    clear.dataset.clear = "";
    nodes.push(clear);
  }
  return nodes;
};

/** @param {ReturnType<typeof emptyFacts>} empty */
const paintEmpty = (empty) => {
  /** @type {HTMLElement} */ (document.getElementById("empty")).hidden =
    empty.emptyHidden;
  const filtered = /** @type {HTMLElement} */ (
    document.getElementById("filtered")
  );
  filtered.hidden = empty.filteredHidden;
  if (!filtered.hidden) {
    filtered.textContent = empty.filtered;
  }
};

/** @param {import("../core/store.js").Task[]} tasks @param {number} showing @param {boolean} logStands */
export const render = (tasks, showing, logStands) => {
  paintEmpty(emptyFacts(tasks.length, showing, filters.on(), logStands));
  phaseBar.hidden = !tasks.length || (logStands && !showing);
  phaseBar.replaceChildren(
    ...segments(store.phases(), filters.narrowed(tasks), filters.holds).flatMap(
      segmentNodes,
    ),
    ...tailNodes(),
  );
};

/** @param {() => void} repaint */
export const onBarClick = (repaint) => {
  phaseBar.onclick = (event) => {
    const button = closest(event, "button");
    if (!button) {
      return;
    }
    if (button.dataset.phase) {
      filters.togglePhase(button.dataset.phase);
    } else if (button.hasAttribute("data-order")) {
      order.toggle();
    } else {
      filters.clear();
    }
    repaint();
  };
};
