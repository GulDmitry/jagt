import { parse } from "../core/grammar.js";

/** @param {string} line */
export const routeLine = (line) => {
  const parsed = parse(line);
  if (parsed && parsed.verb.takesTask && !parsed.task && !parsed.argument) {
    return { parsed, route: "judge" };
  }
  if (parsed && (!parsed.verb.takesTask || parsed.task)) {
    return { parsed, route: "run" };
  }
  return { parsed, route: "interpret" };
};
