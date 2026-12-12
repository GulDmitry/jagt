import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

const FILES = {
  "i18n/en.json": {
    due: "due",
    "meta.next-poll": "next poll {when}",
  },
};
serveFiles(FILES);
const { classes, marked, watchLine } = await import("../components/facts.js");

/** @param {object} fields */
const task = (fields) => /** @type {never} */ (fields);

const EPOCH = 0;

test("noLineIsShown whenTheWatchHasNoNote", () => {
  assert.equal(watchLine(task({ note: "", state: "STOPPED" }), EPOCH), null);
});

test("noLineIsShown whenThereIsNoWatch", () => {
  const absent = [].pop();

  assert.equal(watchLine(absent, EPOCH), null);
});

test("thePollIsDue whenItsTimeHasPassed", () => {
  const watch = task({ nextPollAt: 100, note: "n", state: "WATCHING" });
  const later = 200;

  assert.deepEqual(watchLine(watch, later), { line: "next poll due" });
});

test("thePollIsDue whenItsTimeIsNow", () => {
  const watch = task({ nextPollAt: 100, note: "n", state: "WATCHING" });
  const now = 100;

  assert.deepEqual(watchLine(watch, now), { line: "next poll due" });
});

test("thePollCountsDown whenItsTimeIsAhead", () => {
  const watch = task({ nextPollAt: 30000, note: "n", state: "WATCHING" });

  assert.deepEqual(watchLine(watch, EPOCH), { line: "next poll 30s" });
});

test("theWatchIsStalled whenItIsNotWatching", () => {
  const watch = task({ label: "Review", note: "no answer", state: "STOPPED" });

  assert.deepEqual(watchLine(watch, EPOCH), {
    line: "Review — no answer",
    stalled: true,
  });
});

test("theChecksAreMarked whenThePipelineHasAColour", () => {
  const absent = [].pop();

  assert.deepEqual(
    ["RED", "RUNNING", "GREEN", "NONE", absent].map((pipeline) =>
      marked(task({ pipeline })),
    ),
    [true, true, true, false, false],
  );
});

test("onlyTheNamesAreJoined whenSomeAreFalsy", () => {
  const absent = [].pop();

  assert.equal(classes("a", false, null, absent, "b"), "a b");
});
