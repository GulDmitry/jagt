import * as flags from "./flags.js";
import * as selection from "./selection.js";
import * as tabs from "./tabs.js";
import { byId, closest } from "../core/dom.js";
import { fill, press } from "./say.js";

/** @typedef {HTMLElement | SVGElement} Hit */
/** @typedef {[selector: string, handle: (hit: Hit) => void, repaints: boolean]} Route */

const board = byId("board");

/** @param {Hit} hit @param {string} name */
const datum = (hit, name) => /** @type {string} */ (hit.dataset[name]);

/** @type {Route[]} */
const routes = [
  ["button[data-back]", () => selection.back(), true],
  ["button[data-tab]", (hit) => tabs.choose(datum(hit, "tab")), true],
  [
    "button[data-window]",
    (hit) => tabs.pickWindow(hit.dataset.window || null),
    true,
  ],
  [
    "button[data-file]",
    (hit) => {
      selection.choose(datum(hit, "task"));
      tabs.pick(datum(hit, "task"), datum(hit, "file"));
    },
    true,
  ],
  [
    "button[data-select]",
    (hit) => selection.choose(datum(hit, "select")),
    true,
  ],
  ["button[data-flag]", (hit) => flags.toggle(datum(hit, "flag")), true],
  [
    "button[data-press]",
    (hit) => press(datum(hit, "task"), datum(hit, "press")),
    false,
  ],
  ["button[data-answer]", fill, false],
];

/** @param {{ action: (taskId: string, actionId: string) => void, repaint: () => void }} handlers */
export const onClick = ({ action, repaint }) => {
  /** @type {Route[]} */
  const all = [
    ...routes,
    [
      "button[data-action]",
      (hit) => {
        hit.closest("details")?.removeAttribute("open");
        action(datum(hit, "task"), datum(hit, "action"));
      },
      false,
    ],
  ];
  board.onclick = (event) => {
    for (const [selector, handle, repaints] of all) {
      const hit = closest(event, selector);
      if (hit) {
        handle(hit);
        if (repaints) {
          repaint();
        }
        return;
      }
    }
  };
};
