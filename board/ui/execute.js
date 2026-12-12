import * as store from "../core/store.js";
import { confirmed, openReport } from "./dialogs.js";
import { api } from "../core/api.js";
import { run } from "./act.js";
import { toast } from "./toast.js";

const HANDLED = { clear: true };
const KEPT = { clear: false };

/** @typedef {{ focus?: () => void, argued?: (argument: string) => Promise<boolean>, section?: () => HTMLElement }} Part */
/** @typedef {import("../core/store.js").Verb} Verb */
/** @typedef {NonNullable<ReturnType<typeof import("../core/grammar.js").parse>>} Parsed */

/** @param {Verb} verb @param {string} argument */
const commandUrl = (verb, argument) => {
  let narrowed = "";
  if (argument) {
    narrowed = `?about=${encodeURIComponent(argument)}`;
  }
  return `/api/commands/${encodeURIComponent(verb.id)}${narrowed}`;
};

/** @param {Verb} verb @param {string} argument */
const postCommand = async (verb, argument) => {
  if (verb.confirmation && !(await confirmed(verb.confirmation))) {
    return KEPT;
  }
  const result = await api(commandUrl(verb, argument), { method: "POST" });
  toast(result.message);
  return HANDLED;
};

/** @param {Verb} verb @param {string} argument */
const aboutOf = (verb, argument) => {
  if (verb.aboutOneTask) {
    return argument;
  }
  return null;
};

/** @param {Verb} verb @param {string} argument @param {Part} part */
const report = async (verb, argument, part) => {
  const opened = await openReport(
    `${verb.id} ${store.nameOf(argument)}`.trim(),
    commandUrl(verb, argument),
    {
      about: aboutOf(verb, argument),
      extra: part.section?.(),
      log: verb.id === "tail",
    },
  );
  if (opened) {
    return HANDLED;
  }
  return KEPT;
};

/** @param {Verb} verb @param {Parsed["task"]} task @param {string | undefined} project */
const runTask = async (verb, task, project) => {
  await run(
    /** @type {NonNullable<typeof task>} */ (task).id,
    verb.id,
    project,
  );
  return HANDLED;
};

/** @param {Part} part @param {string} argument */
const handledByPart = async (part, argument) => {
  if (!argument && part.focus) {
    part.focus();
    return true;
  }
  return Boolean(argument && (await part.argued?.(argument)));
};

/** @param {Parsed} parsed @param {(part: string | undefined) => Part} partFor */
export const execute = async (parsed, partFor) => {
  const { verb, argument, task, project } = parsed;
  if (verb.takesTask) {
    return runTask(verb, task, project);
  }
  const part = partFor(verb.part);
  if (verb.report) {
    return report(verb, argument, part);
  }
  if (await handledByPart(part, argument)) {
    return HANDLED;
  }
  return postCommand(verb, argument);
};
