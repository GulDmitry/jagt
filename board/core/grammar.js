import * as store from "./store.js";
import { t } from "./i18n.js";

/** @param {string} word */
const verbFor = (word) => {
  const typed = word.toLowerCase();
  // Its own name first, exactly as the server resolves it: an alias must never shadow another verb's id.
  return (
    store.verbs().find((verb) => verb.id === typed) ||
    store.verbs().find((verb) => (verb.aliases || []).includes(typed))
  );
};

/** @param {NonNullable<ReturnType<typeof verbFor>>} verb @param {string[]} rest */
const withArguments = (verb, rest) => {
  const argument = rest.join(" ");
  if (!verb.takesTask) {
    return { argument, verb };
  }
  const whole = store.taskFor(argument);
  if (whole || !verb.takesProject) {
    return { argument, task: whole, verb };
  }
  const [name, ...project] = rest;
  return {
    argument,
    project: project.join(" "),
    task: store.taskFor(name),
    verb,
  };
};

/** @param {string} line */
export const parse = (line) => {
  const [word, ...rest] = line.trim().split(/\s+/u).filter(Boolean);
  if (!word) {
    return null;
  }
  const verb = verbFor(word);
  if (!verb) {
    return null;
  }
  return withArguments(verb, rest);
};

/** @param {NonNullable<ReturnType<typeof parse>>} parsed */
const taskVerdict = ({ argument, verb }) => {
  if (argument) {
    return { kind: "bad", text: t("grammar.no-task", { argument }) };
  }
  return { kind: "bad", text: t("grammar.needs-task", { verb: verb.id }) };
};

/** @param {string} line */
const plainVerdict = (line) => {
  const [word] = line.split(/\s+/u);
  if (verbFor(word)) {
    return { text: "" };
  }
  return { text: t("grammar.plain", { word }) };
};

/** @param {string} line @returns {{ kind?: string, text: string }} */
export const verdictOf = (line) => {
  if (!line) {
    return { text: "" };
  }
  const parsed = parse(line);
  if (!parsed) {
    return plainVerdict(line);
  }
  if (parsed.verb.takesTask && !parsed.task) {
    return taskVerdict(parsed);
  }
  return { kind: "ok", text: t("grammar.ok", { hint: parsed.verb.hint }) };
};
