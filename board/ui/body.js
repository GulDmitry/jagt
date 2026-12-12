import * as rolelogpane from "./rolelogpane.js";
import * as selection from "./selection.js";
import { hideStaleTip } from "./tips.js";
import { list } from "./list.js";
import { paint } from "./paint.js";

/** @typedef {import("./view.js").View} View */

const board = /** @type {HTMLElement} */ (document.getElementById("board"));

/** @param {View} view @param {View["open"]} open */
const listOf = (view, open) => {
  if (view.shown.length) {
    return list({ ...view, open });
  }
  return null;
};

/** @param {View} view @param {() => void} repaint */
export const body = (view, repaint) => {
  const { open } = view;
  const role = view.logStands;
  board.classList.toggle("open", selection.isOpen() || role);
  let content = null;
  if (open || role) {
    content = [
      listOf(view, open),
      rolelogpane.stand({ ...view, open }, repaint),
    ];
  }
  paint(content, board);
  hideStaleTip();
};
