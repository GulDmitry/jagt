import { duration } from "../core/format.js";
import { t } from "../core/i18n.js";

/** One shape per verdict, so colour is never the only difference. */
const MARKS = {
  FAILED: { glyph: "!", name: "failed" },
  NOT_MET: { glyph: "✗", name: "not-met" },
  PASSED: { glyph: "✓", name: "passed" },
  UNPROVABLE: { glyph: "?", name: "asks" },
};

/** @param {string} ending */
const markOf = (ending) =>
  MARKS[/** @type {keyof typeof MARKS} */ (ending)] || MARKS.FAILED;

/** @param {CardTask} task @param {number} now */
export const resultChips = (task, now) =>
  (task.roleResults || []).map((result) => {
    const { glyph, name } = markOf(result.ending);
    return {
      className: `result ${name}`,
      text: `${glyph} ${result.role}`,
      tip: [
        `${result.role}: ${t(`result.${name}`)}`,
        result.sha,
        result.url,
        t("result.ago", { age: duration(now - result.at) }),
      ]
        .filter(Boolean)
        .join("\n"),
    };
  });
