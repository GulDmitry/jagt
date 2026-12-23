import { marked, watchLine } from "./facts.js";
import { t } from "../core/i18n.js";

const SEVERAL = 1;

/**
 * @typedef {import("../core/store.js").Task} CardTask
 * @typedef {import("../core/store.js").Action} Action
 * @typedef {{ name: string, kind: string, tasks: CardTask[], named?: boolean }} Group
 */

/** @param {Action} action */
export const quickClass = (action) => {
  if (action.primary) {
    return "row-verb primary";
  }
  return "row-verb";
};

/** @param {CardTask} task @param {number} now */
export const stoppedLine = (task, now) => {
  const watch = watchLine(task.autoReview, now);
  if (watch?.stalled) {
    return watch.line;
  }
  return null;
};

/** @param {CardTask} task @param {boolean} selected */
export const rowClass = (task, selected) =>
  [
    "row",
    task.owner.toLowerCase(),
    task.attention === "OPTIONAL" && "optional",
    selected && "selected",
    task.flagged && "flagged",
  ]
    .filter(Boolean)
    .join(" ");

/** @param {CardTask} task @param {boolean} changed @param {string | null} stopped */
export const pickFacts = (task, changed, stopped) =>
  [
    marked(task) &&
      `checks: ${task.pipelineSaid || task.pipeline.toLowerCase()}`,
    stopped,
    changed && t("list.changed"),
  ]
    .filter(Boolean)
    .join(", ");

/** @param {CardTask[]} tasks */
export const manyProjects = (tasks) =>
  new Set(
    tasks
      .flatMap((task) => (task.repos || []).map((repo) => repo.project))
      .filter(Boolean),
  ).size > SEVERAL;

/** @param {CardTask[]} rest */
const projectsOf = (rest) => {
  const named = [...new Set(rest.map((task) => task.project))]
    .filter(Boolean)
    .sort((first, second) => first.localeCompare(second, "en"));
  if (rest.some((task) => !task.project)) {
    return [...named, null];
  }
  return named;
};

/** @param {CardTask[]} rest @param {boolean} many */
const projectGroups = (rest, many) => {
  if (many) {
    return projectsOf(rest).map((project) => ({
      kind: "project",
      name: project || "",
      tasks: rest.filter((task) => (task.project || null) === project),
    }));
  }
  return [{ kind: "project", name: "", tasks: rest }];
};

/** @param {CardTask[]} shown @param {boolean} many @param {(task: CardTask) => boolean} [flagged] */
export const grouped = (shown, many, flagged = () => false) => {
  const leading = shown.filter(flagged);
  const ordered = [
    ...leading.map((task) => ({ ...task, flagged: true })),
    ...shown.filter((task) => !leading.includes(task)),
  ];
  return projectGroups(ordered, many).filter((group) => group.tasks.length);
};
