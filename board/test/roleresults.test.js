import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

serveFiles({
  "i18n/en.json": {
    "result.ago": "{age} ago",
    "result.asks": "asks",
    "result.failed": "failed",
    "result.not-met": "not met",
    "result.passed": "passed",
  },
});
const { resultChips } = await import("../components/resultfacts.js");

const MINUTE = 60_000;
const NOW = 100_000_000;
const SHA = "proj@0123456789abcdef";
const URL = "https://dev.example.test";

/** @param {string} ending @param {string} [role] */
const result = (ending, role = "acceptance") => ({
  at: NOW - MINUTE,
  ending,
  role,
  sha: SHA,
  url: URL,
});

/** @param {object[] | null} roleResults */
const chips = (roleResults) =>
  resultChips(/** @type {never} */ ({ roleResults }), NOW);

// scenario: board-judgement/a-check-ended-on-the-tip
test("aCardShowsOneShapePerVerdict whenARoleEndedACheckOnTheTip", () => {
  const shown = chips(
    ["PASSED", "NOT_MET", "UNPROVABLE", "FAILED"].map((each) => result(each)),
  );

  assert.deepEqual(
    shown.map((each) => each.className),
    ["result passed", "result not-met", "result asks", "result failed"],
  );
  assert.deepEqual(
    shown.map((each) => each.text),
    ["✓ acceptance", "✗ acceptance", "? acceptance", "! acceptance"],
  );
});

test("theHoverNamesRoleVerdictShaEnvironmentAndAge", () => {
  const [shown] = chips([result("NOT_MET")]);

  assert.equal(shown.tip, `acceptance: not met\n${SHA}\n${URL}\n1m ago`);
});

test("theHoverOmitsTheEnvironmentWhereNoneWasNamed", () => {
  const [shown] = chips([{ ...result("PASSED"), url: "" }]);

  assert.equal(shown.tip, `acceptance: passed\n${SHA}\n1m ago`);
});

test("aCardShowsNothingWhereNoRoleHasAResult", () => {
  assert.deepEqual(chips([]), []);
  assert.deepEqual(chips(null), []);
});

test("aVerdictTheBoardDoesNotKnowIsDrawnAsFailed", () => {
  const [shown] = chips([result("SOMETHING_NEW")]);

  assert.equal(shown.text, "! acceptance");
});
