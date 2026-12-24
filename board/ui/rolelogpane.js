import * as rolelog from "./rolelog.js";
import { RoleLog } from "../components/RoleLog.js";
import { html } from "../components/html.js";
import { pane } from "./pane.js";

/** @typedef {import("./view.js").View} View */

/** @param {View} view @param {() => void} repaint */
export const stand = (view, repaint) => {
  const role = rolelog.open();
  if (role) {
    return html`<${RoleLog}
      role=${role}
      lines=${rolelog.shown()}
      filter=${rolelog.filter()}
      onfilter=${rolelog.filterBy}
    />`;
  }
  return pane(view, repaint);
};
