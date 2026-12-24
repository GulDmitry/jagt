import * as repliesOpened from "./repliesOpened.js";
import * as tabs from "./tabs.js";
import { Pane } from "../components/Pane.js";
import { cardOf } from "./panecard.js";
import { html } from "../components/html.js";

/** @param {import("./view.js").OpenView} view @param {() => void} repaint */
export const pane = (view, repaint) =>
  html`<${Pane}
    card=${cardOf(view, repaint)}
    tab=${tabs.current()}
    shown=${tabs.shown(view.open, repaint)}
    peek=${tabs.peek(view.open)}
    fresh=${repliesOpened.fresh(view.open)}
  />`;
