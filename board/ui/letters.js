import * as launch from "./launch.js";
import * as selection from "./selection.js";
import * as tabs from "./tabs.js";
import { ordered } from "./view.js";

const FORWARD = 1;
const BACKWARD = -1;

/** @param {string} id */
const tab = (id) => () => {
  if (selection.paneShown()) {
    tabs.choose(id);
  }
};

/** @type {Record<string, () => void>} */
export const letters = Object.fromEntries([
  ["j", () => selection.step(ordered(), FORWARD)],
  ["k", () => selection.step(ordered(), BACKWARD)],
  ["n", () => selection.nextRequired(ordered())],
  ["t", () => launch.open()],
  ["o", tab("code")],
  ["g", tab("diff")],
]);
