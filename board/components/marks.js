import {
  classes,
  requestLines,
  ringed,
  statusClass,
  statusTip,
  watchLine,
} from "./facts.js";
import { html, when } from "./html.js";
import { duration } from "../core/format.js";
import { httpOnly } from "../core/dom.js";
import { t } from "../core/i18n.js";

/** @typedef {import("../core/store.js").Task} CardTask */

export const ApprovalTick = () =>
  html`<span
    class="tick"
    role="img"
    aria-label=${t("request-approved")}
    tabindex="0"
    data-tip=${t("request-approved")}
    >✓</span
  >`;

/** @param {{ task: CardTask }} props */
export const ChecksDot = ({ task }) => {
  const said = t("meta.checks", {
    said: task.pipelineSaid || task.pipeline.toLowerCase(),
  });
  return html`<span
    class=${`checks ${task.pipeline.toLowerCase()}`}
    role="img"
    aria-label=${said}
    tabindex="0"
    data-tip=${when(task.pipelineUnread, `${said}\n${t("meta.checks.fail")}`, said)}
  ></span>`;
};

/** @param {{ task: CardTask, stalled: import("./facts.js").Stalled | null, now: number }} props */
export const StatusChip = ({ task, stalled, now }) => {
  const { tip, live } = statusTip(task, stalled);
  return html`<span
    class=${statusClass(task, stalled, live)}
    data-tip=${tip || null}
    tabindex=${when(tip, "0", null)}
    role=${when(live, "img", null)}
    aria-label=${when(live, `${task.statusLabel}, ${t("meta.live")}`, null)}
    >${task.statusLabel}${" "}
    <span class="age">${duration(now - task.statusSince)}</span></span
  >`;
};

/** @param {string} label @param {number | undefined} openedAt @param {number} now */
const chipText = (label, openedAt, now) => {
  if (openedAt) {
    return `${label} ${duration(now - openedAt)}`;
  }
  return label;
};

/** @param {{ url: string, label: string, openedAt?: number, task: CardTask, sole: boolean, now: number }} props */
export const RequestChip = ({ url, label, openedAt, task, sole, now }) => {
  const watch = watchLine(task.autoReview, now);
  const lines = requestLines(task, openedAt, watch);
  const approved = sole && task.approved;
  return html`<a
    href=${httpOnly(url)}
    target="_blank"
    rel="noreferrer"
    class=${classes(
      "mr-age",
      approved && "approved",
      sole && ringed(task, watch?.stalled) && "stalled",
    )}
    data-tip=${lines.join("\n")}
    >${chipText(label, openedAt, now)}${when(approved, " ✓")}</a
  >`;
};
