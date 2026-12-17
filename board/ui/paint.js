import { draw } from "./mermaid.js";
import { render } from "preact";

/** @param {object | null} vnode @param {HTMLElement} root */
export const paint = (vnode, root) => {
  render(vnode, root);
  draw(root);
};
