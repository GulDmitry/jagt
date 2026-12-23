import {
  pickFacts,
  quickClass,
  rowClass,
  shows,
  stoppedLine,
  tip,
} from "../components/rows.js";
import assert from "node:assert/strict";
import { test } from "node:test";

/** @param {object} fields */
const task = (fields) => /** @type {never} */ (fields);

const EPOCH = 0;

test("theQuickVerbIsPrimary whenTheActionIs", () => {
  assert.deepEqual(
    [{ primary: true }, {}].map((action) => quickClass(task(action))),
    ["row-verb primary", "row-verb"],
  );
});

test("theRowNamesItsOwnerAndState whenOptionalAndSelected", () => {
  const row = rowClass(task({ attention: "OPTIONAL", owner: "AGENT" }), true);

  assert.equal(row, "row agent optional selected");
});

test("theRowIsPlain whenRequiredAndNotSelected", () => {
  const row = rowClass(task({ attention: "REQUIRED", owner: "HUMAN" }), false);

  assert.equal(row, "row human");
});

test("noLineIsStopped whenTheWatchRunsOnSchedule", () => {
  const watching = {
    autoReview: { nextPollAt: 10, note: "n", state: "WATCHING" },
  };

  assert.equal(stoppedLine(task(watching), EPOCH), null);
});

test("theStopIsSaid whenTheWatchStalled", () => {
  const stalled = {
    autoReview: { label: "Review", note: "no answer", state: "STOPPED" },
  };

  assert.equal(stoppedLine(task(stalled), EPOCH), "Review — no answer");
});

test("theFactsListEveryUnprintedFact whenChangedAndChecked", () => {
  const label = pickFacts(
    task({
      alias: "a1",
      id: "ABC-42",
      pipeline: "RED",
      pipelineSaid: "tests fail",
      statusLabel: "In work",
      title: "Fix",
    }),
    true,
    "stopped",
  );

  assert.equal(label, "checks: tests fail, stopped, list.changed");
});

test("theChecksAreLowercased whenThePipelineSaidNothing", () => {
  const label = pickFacts(
    task({ id: "ABC-42", pipeline: "RED", statusLabel: "Done" }),
    false,
    null,
  );

  assert.equal(label, "checks: red");
});

test("noLineIsStopped whenTheTaskHasNoWatch", () => {
  assert.equal(stoppedLine(task({}), EPOCH), null);
});

test("noBadgeIsShown whenTheTaskIsPaused", () => {
  const paused = task({
    ask: "you can lift the pause",
    stop: { kind: "PAUSE" },
  });

  assert.ok(!shows(paused));
});

test("theBadgeIsShown whenTheTaskAsksAndIsNotPaused", () => {
  const asking = task({ ask: "read the plan", stop: { kind: "GUARD" } });

  assert.ok(shows(asking));
});

test("noBadgeIsShown whenTheTaskAsksNothing", () => {
  assert.ok(!shows(task({ ask: "" })));
});

test("theStatusHoverHoldsTheHint whenTheTaskIsPaused", () => {
  const paused = task({ hint: "lift your pause", stop: { kind: "PAUSE" } });

  assert.equal(tip(paused, null), "lift your pause");
});

test("theStatusHoverHoldsTheStopThenTheHint whenPausedAndStopped", () => {
  const paused = task({ hint: "lift your pause", stop: { kind: "PAUSE" } });

  assert.equal(
    tip(paused, "Review — no answer"),
    "Review — no answer\n\nlift your pause",
  );
});

test("theStatusHoverIsEmpty whenTheTaskIsNotPausedAndNothingStopped", () => {
  const waiting = task({ hint: "press ship", stop: { kind: "GUARD" } });

  assert.equal(tip(waiting, null), "");
});
