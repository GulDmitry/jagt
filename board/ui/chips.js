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

/** @param {import("../core/store.js").Reach[]} lost */
const reachLabel = (lost) => {
  const [first, second] = lost;
  if (second) {
    return t("header.reach.count", { count: lost.length });
  }
  return first?.said ?? "";
};

const renderReach = () => {
  const lost = store.reach();
  reachChip.hidden = !lost.length;
  reachChip.textContent = reachLabel(lost);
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
  if (one.verb || one.kind === "BAD") {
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
const tipOf = (one) =>
  t(`${one.key}.tip`, { detail: one.detail, since: sinceOf(one) });

/** @param {import("../core/store.js").Chip} one */
const roleChip = (one) => {
  const node = make(tagOf(one), kindClass[one.kind], t(one.key));
  if (one.verb) {
    node.dataset.verb = one.verb;
  }
  node.dataset.key = one.key;
  node.dataset.tip = tipOf(one);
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

/** @param {Event} event */
const chipOf = (event) => {
  const node = /** @type {HTMLElement | null} */ (
    /** @type {HTMLElement} */ (event.target).closest("[data-key]")
  );
  return store.chips().find((one) => one.key === node?.dataset.key);
};

/** @param {(verb: string) => void} press */
export const onVerbClick = (press) => {
  roleChips.onclick = (event) => {
    const chip = chipOf(event);
    if (chip?.kind !== "BAD" && chip?.verb) {
      press(chip.verb);
    }
  };
};

/** @param {(chip: import("../core/store.js").Chip, said: string) => void} open */
export const onDetailClick = (open) => {
  roleChips.addEventListener("click", (event) => {
    const chip = chipOf(event);
    if (chip?.kind === "BAD") {
      open(chip, tipOf(chip));
    }
  });
};

/** @param {() => void} open */
export const onJobsClick = (open) => {
  jobsChip.onclick = open;
};

/** @param {(lost: import("../core/store.js").Reach[]) => void} open */
export const onReachClick = (open) => {
  reachChip.onclick = () => open(store.reach());
};
