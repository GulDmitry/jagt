import * as store from "../core/store.js";
import { nextRun, reachText } from "../core/reachtext.js";
import { full } from "../core/time.js";
import { make } from "../core/dom.js";
import { t } from "../core/i18n.js";

const jobsChip = /** @type {HTMLButtonElement} */ (
  document.getElementById("jobs-pulse")
);
const reachChip = /** @type {HTMLButtonElement} */ (
  document.getElementById("reach-lost")
);
const roleChips = /** @type {HTMLElement} */ (
  document.getElementById("role-chips")
);

const renderJobs = () => {
  const jobs = store.jobs();
  if (!jobs?.failing.length) {
    jobsChip.hidden = true;
    return;
  }
  jobsChip.hidden = false;
  // The stamp is the last change's, so it goes into the past: past means DUE.
  jobsChip.textContent = t("jobs-failed", {
    count: jobs.count,
    failing: jobs.failing.length,
  });
  jobsChip.dataset.tip = t("header.jobs.tip", {
    failed: jobs.failing.join("\n"),
    next: nextRun(jobs.nextRunAt),
  });
};

const renderReach = () => {
  const lost = store.reach();
  reachChip.hidden = !lost.length;
  reachChip.textContent = lost.map((one) => one.said).join(" · ");
  reachChip.dataset.tip = reachText(lost);
};

/** @type {Record<import("../core/store.js").Chip["kind"], string>} */
const kindClass = {
  BAD: "chip bad",
  NOTE: "chip",
  PAUSED: "chip paused",
  STALLED: "chip stalled",
};

/** @param {import("../core/store.js").Chip} one */
const tagOf = (one) => {
  if (one.verb) {
    return "button";
  }
  return "span";
};

/** @param {import("../core/store.js").Chip} one */
const sinceOf = (one) => {
  if (one.at) {
    return full(one.at);
  }
  return "";
};

/** @param {import("../core/store.js").Chip} one */
const roleChip = (one) => {
  const node = make(tagOf(one), kindClass[one.kind], t(one.key));
  if (one.verb) {
    node.dataset.verb = one.verb;
  }
  node.dataset.tip = t(`${one.key}.tip`, {
    detail: one.detail,
    since: sinceOf(one),
  });
  return node;
};

const renderRoleChips = () => {
  roleChips.replaceChildren(...store.chips().map(roleChip));
};

export const render = () => {
  renderJobs();
  renderReach();
  renderRoleChips();
};

/** @param {(verb: string) => void} press */
export const onVerbClick = (press) => {
  roleChips.onclick = (event) => {
    const verb = /** @type {HTMLElement} */ (event.target).closest(
      "[data-verb]",
    );
    if (verb instanceof HTMLElement) {
      press(/** @type {string} */ (verb.dataset.verb));
    }
  };
};

/** @param {() => void} open */
export const onJobsClick = (open) => {
  jobsChip.onclick = open;
};

/** @param {(lost: import("../core/store.js").Reach[]) => void} open */
export const onReachClick = (open) => {
  reachChip.onclick = () => open(store.reach());
};
