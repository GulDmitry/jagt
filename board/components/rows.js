import { classes, marked, paused, watchLine } from "./facts.js";
import { t } from "../core/i18n.js";

const SEVERAL = 1;

/**
 * @typedef {{ name: string, kind: string, tasks: CardTask[] }} Group
 */

/** @param {Action} action */
export const quickClass = (action) =>
  classes("row-verb", action.primary && "primary");

/** @param {CardTask} task @param {number} now */
export const stoppedLine = (task, now) => {
  const watch = watchLine(task.autoReview, now);
  return (watch?.stalled && watch.line) || null;
};

/** @param {CardTask} task */
export const shows = (task) => task.ask && !paused(task);

/** @param {CardTask} task @param {string | null} stopped */
export const tip = (task, stopped) =>
  [stopped, paused(task) && task.hint].filter(Boolean).join("\n\n");

/** @param {CardTask} task @param {boolean} selected */
export const rowClass = (task, selected) =>
  classes(
    "row",
    task.owner.toLowerCase(),
    task.attention === "OPTIONAL" && "optional",
    selected && "selected",
    task.flagged && "flagged",
  );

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
  const shelved = shown.filter((task) => task.shelved);
  const working = shown.filter((task) => !task.shelved);
  const leading = working.filter(flagged);
  const ordered = [
    ...leading.map((task) => ({ ...task, flagged: true })),
    ...working.filter((task) => !leading.includes(task)),
  ];
  return [
    ...projectGroups(ordered, many),
    { kind: "shelf", name: t("list.shelf"), tasks: shelved },
  ].filter((group) => group.tasks.length);
};
