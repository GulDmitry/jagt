import * as chips from "./chips.js";
import * as phasebar from "./phasebar.js";
import * as store from "../core/store.js";
import { api } from "../core/api.js";
import { t } from "../core/i18n.js";

const waitingLabel = /** @type {HTMLElement} */ (
  document.getElementById("waiting")
);
const autoReviewChip = /** @type {HTMLElement} */ (
  document.getElementById("auto-review")
);

/** @param {import("../core/store.js").Task[]} tasks @param {number} showing @param {boolean} logStands */
export const render = (tasks, showing, logStands) => {
  const waiting = tasks.filter((task) => task.attention === "REQUIRED").length;
  waitingLabel.hidden = !waiting;
  waitingLabel.textContent = t(
    "header.waiting",
    Object.fromEntries([["n", waiting]]),
  );
  autoReviewChip.hidden = store.autoReview().enabled;
  autoReviewChip.textContent = store.autoReview().summary || "";
  chips.render();
  phasebar.render(tasks, showing, logStands);
};

export const showVersion = async () => {
  const info = await api("/actuator/info").catch(() => ({}));
  const version = info.build?.version;
  if (version) {
    /** @type {HTMLElement} */ (document.getElementById("title")).dataset.tip =
      `jagt ${version}`;
  }
};
