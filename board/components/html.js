import { h } from "preact";
import htm from "htm";

export const html = htm.bind(h);

/** @param {unknown} condition @param {any} yes @param {any} [no] @returns {any} */
export const when = (condition, yes, no = "") => {
  if (condition) {
    return yes;
  }
  return no;
};
