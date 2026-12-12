import * as repliesOpened from "./repliesOpened.js";
import * as tabs from "./tabs.js";
import { blockedOn, offersOn, sayingOn } from "./offers.js";
import { Pane } from "../components/Pane.js";
import { html } from "../components/html.js";

/** @param {import("./view.js").OpenView} view @param {() => void} repaint */
export const pane = ({ open, manyProjects, flagged, now }, repaint) =>
  html`<${Pane}
    card=${{
      blocked: blockedOn(open),
      flagged,
      manyProjects,
      now,
      offers: offersOn(open),
      quiet: sayingOn(open),
      task: open,
    }}
    tab=${tabs.current()}
    shown=${tabs.shown(open, repaint)}
    peek=${tabs.peek(open)}
    fresh=${repliesOpened.fresh(open)}
  />`;
