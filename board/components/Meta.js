import { ApprovalTick, ChecksDot, RequestChip, StatusChip } from "./marks.js";
import { classes, marked, ringed, shownRepos, watchLine } from "./facts.js";
import { html, when } from "./html.js";
import { resultChips } from "./resultfacts.js";
import { t } from "../core/i18n.js";

const SEVERAL = 1;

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

/** @param {{ task: CardTask, now: number }} props */
const RoleResults = ({ task, now }) =>
  resultChips(task, now).map(
    (chip) =>
      html`<span class=${chip.className} data-tip=${chip.tip} tabindex="0"
        >${chip.text}</span
      > `,
  );

/** @param {{ task: CardTask, manyProjects: boolean, now: number }} props */
export const Meta = ({ task, manyProjects, now }) => {
  const many = /** @type {unknown[]} */ (task.repos).length > SEVERAL;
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
    <${RoleResults} task=${task} now=${now} />
    ${where} ${when(marked(task), html`<${ChecksDot} task=${task} />`)}
  </div>`;
};
