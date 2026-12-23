import { foldRuns, passOf } from "../components/historyfacts.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const NONE = 0;
const ONE = 1;
const TWO = 2;
const THREE = 3;
const PASS = ["VERIFYING", "NOT_SHIPPED", "PUSHING"];

/** @param {string[]} statuses oldest first */
const history = (...statuses) =>
  statuses.map((status, at) => ({
    at,
    label: status.toLowerCase(),
    status,
  }));
const counts = (/** @type {{ count: number }[]} */ runs) =>
  runs.map((run) => run.count);
const statusesOf = (/** @type {{ status: string }[]} */ steps) =>
  steps.map((step) => step.status);

test("theRunShowsOnceWithItsCount whenThreeStepsRepeatThreeTimesInARow", () => {
  const steps = history("OPEN", ...PASS, ...PASS, ...PASS);

  const folded = foldRuns(steps);

  assert.deepEqual(counts(folded), [THREE, ONE]);
  assert.deepEqual(folded[NONE].steps, steps.slice(ONE));
  assert.deepEqual(folded[ONE].steps, steps.slice(NONE, ONE));
});

test("aPassNamesOneRoundOfTheRun whenTheRunRepeatsThreeTimes", () => {
  const steps = history("OPEN", "VERIFYING", "PUSHING", "VERIFYING", "PUSHING");

  assert.deepEqual(statusesOf(passOf(foldRuns(steps)[NONE])), [
    "VERIFYING",
    "PUSHING",
  ]);
});

test("oneStepFoldsToo whenItRepeatsRightAfterItself", () => {
  const folded = foldRuns(history("OPEN", "PUSHING", "PUSHING", "PUSHING"));

  assert.deepEqual(counts(folded), [THREE, ONE]);
});

test("theOpeningStepStaysAlone whenTheNextStepsRepeatIt", () => {
  const steps = history("PUSHING", "PUSHING", "PUSHING");

  const folded = foldRuns(steps);

  assert.deepEqual(counts(folded), [TWO, ONE]);
  assert.deepEqual(folded[ONE].steps, steps.slice(NONE, ONE));
});

test("everyStepShowsOnItsOwn whenNothingRepeatsRightAfterItself", () => {
  const folded = foldRuns(history("OPEN", "VERIFYING", "PUSHING", "VERIFYING"));

  assert.deepEqual(
    folded.map((run) => statusesOf(run.steps)),
    [["VERIFYING"], ["PUSHING"], ["VERIFYING"], ["OPEN"]],
  );
});

test("theRunEndsWhereTheRepeatBreaks whenAStepFollowsTheLastFullPass", () => {
  const folded = foldRuns(
    history(
      "OPEN",
      "VERIFYING",
      "PUSHING",
      "VERIFYING",
      "PUSHING",
      "VERIFYING",
      "NOT_SHIPPED",
    ),
  );

  assert.deepEqual(counts(folded), [ONE, ONE, TWO, ONE]);
  assert.deepEqual(statusesOf(folded[TWO].steps), [
    "VERIFYING",
    "PUSHING",
    "VERIFYING",
    "PUSHING",
  ]);
});

test("noEntryExists whenTheHistoryIsEmpty", () => {
  assert.deepEqual(foldRuns([]), []);
});

test.describe("twoStepsAreNotARepeat whenTheyDifferInOneField", () => {
  for (const [field, other] of Object.entries({
    label: { label: "shipping" },
    origin: { origin: "MCP" },
    role: { role: "security" },
    status: { status: "SHIPPING" },
  })) {
    test(field, () => {
      const steps = history("OPEN", "PUSHING", "PUSHING");
      steps[TWO] = { ...steps[TWO], ...other };

      assert.deepEqual(counts(foldRuns(steps)), [ONE, ONE, ONE]);
    });
  }
});
