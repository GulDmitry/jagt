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
import { html, when } from "./html.js";
import { duration } from "../core/format.js";
import { httpOnly } from "../core/dom.js";
import { t } from "../core/i18n.js";

const SEVERAL = 1;

/** @typedef {import("./facts.js").Stalled} Stalled */
/** @typedef {import("../core/store.js").Task} CardTask */

/** @param {string} label @param {number | undefined} openedAt @param {number} now */
const chipText = (label, openedAt, now) => {
  if (openedAt) {
    return `${label} ${duration(now - openedAt)}`;
  }
  return label;
};

/** @param {{ url: string, label: string, openedAt?: number, task: CardTask, sole: boolean, now: number }} props */
const RequestChip = ({ url, label, openedAt, task, sole, now }) => {
  const watch = watchLine(task.autoReview, now);
  const lines = requestLines(task, openedAt, watch);
  const approved = sole && task.approved;
  const text = chipText(label, openedAt, now);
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
    >${text}${when(approved, " ✓")}</a
  >`;
};

const ApprovalTick = () =>
  html`<span
    class="tick"
    role="img"
    aria-label=${t("request-approved")}
    tabindex="0"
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
    tabindex="0"
    data-tip=${when(task.pipelineUnread, `${said}\n${t("meta.checks.fail")}`, said)}
  ></span>`;
};

/** @param {{ task: CardTask, stalled: Stalled | null, now: number }} props */
const StatusChip = ({ task, stalled, now }) => {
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

/** @param {{ repo: import("../core/store.js").TaskRepo, task: CardTask, now: number }} props */
const RepoChip = ({ repo, task, now }) =>
  when(
    repo.reviewRequestUrl,
    html`<${RequestChip}
      url=${repo.reviewRequestUrl}
      label=${repo.project}
      task=${task}
      sole=${false}
      now=${now}
    />`,
    repo.project,
  );

/** @param {{ task: CardTask, now: number }} props */
const Repositories = ({ task, now }) =>
  html`<span
    class=${classes(
      "repos",
      ringed(task, watchLine(task.autoReview, now)?.stalled) && "stalled",
    )}
    >${shownRepos(task).map(
      (repo, index) =>
        html`${when(index, " + ")}<${RepoChip}
            repo=${repo}
            task=${task}
            now=${now}
          />`,
    )}${when(task.approved, html` <${ApprovalTick} />`)}</span
  >`;

/** @param {{ task: CardTask, manyProjects: boolean, now: number }} props */
const Sole = ({ task, manyProjects, now }) => {
  if (task.reviewRequestUrl) {
    return html`<${RequestChip}
      url=${task.reviewRequestUrl}
      label=${when(manyProjects, task.project, t("request"))}
      openedAt=${task.requestOpenedAt}
      task=${task}
      sole=${true}
      now=${now}
    />`;
  }
  return when(manyProjects, html`<span>${task.project}</span>`);
};

/** @param {{ task: CardTask, manyProjects: boolean, now: number }} props */
export const Meta = ({ task, manyProjects, now }) => {
  const many = (task.repos || []).length > SEVERAL;
  const watch = watchLine(task.autoReview, now);
  const stalled = when(
    !many && !task.reviewRequestUrl && watch?.stalled,
    watch,
    null,
  );
  const where = when(
    many,
    html`<${Repositories} task=${task} now=${now} />`,
    html` <${Sole} task=${task} manyProjects=${manyProjects} now=${now} />`,
  );
  return html`<div class="meta">
    <${StatusChip} task=${task} now=${now} stalled=${stalled} />
    ${where} ${when(marked(task), html`<${ChecksDot} task=${task} />`)}
  </div>`;
};
