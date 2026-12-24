import * as picks from "./picks.js";
import * as tabs from "./tabs.js";
import { blockedOn, offersOn, sayingOn } from "./offers.js";
import { toast } from "./toast.js";

/** @param {string} message */
const announce = (message) => {
  toast(message);
  tabs.forget();
};

/** @param {import("./view.js").OpenView} view @param {() => void} repaint */
export const cardOf = ({ flagged, manyProjects, now, open }, repaint) => ({
  blocked: blockedOn(open),
  drafts: picks.model(open, { announce, repaint }),
  flagged,
  manyProjects,
  now,
  offers: offersOn(open),
  quiet: sayingOn(open),
  task: open,
});
