import { api } from "../core/api.js";
import { t } from "../core/i18n.js";

const SINGLE = 1;

/** @typedef {{ ticket: string, notes: string, planned: boolean, chosen: string, projectCount: number }} Form */

/** @param {Form} form */
export const problem = ({ ticket, notes, planned, chosen, projectCount }) => {
  const key = ticket.trim();
  if (/\s/u.test(key)) {
    return t("launch.problem.words");
  }
  if (!key && !notes.trim()) {
    return t("launch.problem.empty");
  }
  if (!key && !chosen && projectCount !== SINGLE) {
    return t("launch.problem.notes");
  }
  if (chosen || planned) {
    return null;
  }
  return t("launch.problem.project");
};

/**
 * @param {{ baseBranch: string, notes: string, planned: boolean, project: string, ref: string, strategy: string }} form
 */
export const send = ({
  baseBranch,
  notes,
  planned,
  project,
  ref,
  strategy,
}) => {
  let mode = null;
  if (planned) {
    mode = "plan";
  }
  return api("/api/tasks", {
    body: JSON.stringify({ baseBranch, mode, notes, project, ref, strategy }),
    headers: { "Content-Type": "application/json" },
    method: "POST",
  });
};
