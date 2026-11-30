import { httpOnly } from "../core/dom.js";
import { duration } from "../core/format.js";
import { t } from "../core/i18n.js";
import {
  classes,
  marked,
  requestLines,
  ringed,
  shownRepos,
  statusClass,
  statusTip,
  watchLine,
} from "./facts.js";
import { html } from "./html.js";

/** @typedef {import("./facts.js").Stalled} Stalled */
/** @typedef {import("../core/store.js").Task} CardTask */

/** @param {{ url: string, label: string, openedAt?: number, task: CardTask, sole: boolean, now: number }} props */
const RequestChip = ({ url, label, openedAt = 0, task, sole, now }) => {
  const watch = watchLine(task.autoReview, now);
  const lines = requestLines(task, openedAt, watch);
  const approved = sole && task.approved;
  const text = openedAt > 0 ? `${label} ${duration(now - openedAt)}` : label;
  return html`<a
    href=${httpOnly(url)}
    target="_blank"
    rel="noreferrer"
    class=${classes("mr-age", approved && "approved", sole && ringed(task, watch?.stalled) && "stalled")}
    data-tip=${lines.join("\n")}
    >${text}${approved ? " ✓" : ""}</a
  >`;
};

const ApprovalTick = () =>
  html`<span
    class="tick"
    role="img"
    aria-label=${t("request-approved")}
    tabindex=${0}
    data-tip=${t("request-approved")}
    >✓</span
  >`;

/** @param {{ task: CardTask }} props */
const ChecksDot = ({ task }) => {
  const said = t("meta.checks", {
    said: task.pipelineSaid || task.pipeline.toLowerCase(),
  });
  return html`<span
    class=${`checks ${task.pipeline.toLowerCase()}`}
    role="img"
    aria-label=${said}
    tabindex=${0}
    data-tip=${task.pipelineUnread ? `${said}\n${t("meta.checks.fail")}` : said}
  ></span>`;
};

/** @param {{ task: CardTask, stalled: Stalled | null, now: number }} props */
const StatusChip = ({ task, stalled, now }) => {
  const { tip, live } = statusTip(task, stalled);
  return html`<span
    class=${statusClass(task, stalled, live)}
    data-tip=${tip || undefined}
    tabindex=${tip ? 0 : undefined}
    role=${live ? "img" : undefined}
    aria-label=${live ? `${task.statusLabel}, ${t("meta.live")}` : undefined}
    >${task.statusLabel}${" "}
    <span class="age">${duration(now - task.statusSince)}</span></span
  >`;
};

/** @param {{ task: CardTask, now: number }} props */
const Repositories = ({ task, now }) =>
  html`<span
    class=${classes("repos", ringed(task, watchLine(task.autoReview, now)?.stalled) && "stalled")}
    >${shownRepos(task).map(
      (repo, index) =>
        html`${index ? " + " : ""}${
          repo.reviewRequestUrl
            ? html`<${RequestChip}
                url=${repo.reviewRequestUrl}
                label=${repo.project}
                openedAt=${0}
                task=${task}
                sole=${false}
                now=${now}
              />`
            : repo.project
        }`,
    )}${task.approved ? html` <${ApprovalTick} />` : ""}</span
  >`;

/** @param {{ task: CardTask, manyProjects: boolean, now: number }} props */
export function Meta({ task, manyProjects, now }) {
  const many = (task.repos || []).length > 1;
  const watch = watchLine(task.autoReview, now);
  return html`<div class="meta">
    <${StatusChip}
      task=${task}
      now=${now}
      stalled=${!many && !task.reviewRequestUrl && watch?.stalled ? watch : null}
    />
    ${
      many
        ? html`<${Repositories} task=${task} now=${now} />`
        : html` ${
            task.reviewRequestUrl
              ? html`<${RequestChip}
                  url=${task.reviewRequestUrl}
                  label=${manyProjects ? task.project : t("request")}
                  openedAt=${task.requestOpenedAt}
                  task=${task}
                  sole=${true}
                  now=${now}
                />`
              : manyProjects
                ? html`<span>${task.project}</span>`
                : ""
          }`
    }
    ${marked(task) ? html`<${ChecksDot} task=${task} />` : ""}
  </div>`;
}
