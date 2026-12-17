import * as repliesOpened from "./repliesOpened.js";
import * as seen from "./seen.js";
import * as selection from "./selection.js";
import * as tabs from "./tabs.js";

/** @param {import("./view.js").View} view */
export const noted = ({ tasks, open }) => {
  seen.note(tasks, [null, open][Number(Boolean(selection.paneShown()))]);
  if (open && selection.paneShown() && tabs.current() === "round") {
    repliesOpened.note(open);
  }
};
