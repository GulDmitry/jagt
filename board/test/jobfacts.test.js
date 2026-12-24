import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

const FILES = {
  "i18n/en.json": {
    due: "due",
    "jobs.ago": "{when} ago",
    "jobs.at-start": "at start",
    "jobs.failed": "failed",
    "jobs.fine": "fine",
    "jobs.in": "in {when}",
    "jobs.never": "never",
    "jobs.not-again": "not again",
    "jobs.not-yet": "not yet",
    "jobs.running": "running",
  },
};
serveFiles(FILES);
const { ago, dot, next, summaryOf, tables, verdict } =
  await import("../components/jobfacts.js");

/** @param {object} fields */
const job = (fields) => /** @type {never} */ (fields);

test.describe("theDotFollowsTheLastRun", () => {
  for (const [
    name,
    fields,
    expected,
  ] of /** @type {[string, object, string][]} */ ([
    ["red whenItFailed", { lastError: "x", running: true }, "red"],
    ["running whenItRuns", { lastStartedAt: 1, running: true }, "running"],
    ["green whenItRanFine", { lastStartedAt: 1 }, "green"],
    ["empty whenItNeverRan", {}, ""],
  ])) {
    test(name, () => assert.equal(dot(job(fields)), expected));
  }
});

test.describe("theVerdictFollowsTheLastRun", () => {
  for (const [
    name,
    fields,
    expected,
  ] of /** @type {[string, object, string][]} */ ([
    ["failed whenItFailed", { lastError: "x", running: true }, "failed"],
    ["running whenItRuns", { running: true }, "running"],
    ["fine whenItRanFine", { lastStartedAt: 1 }, "fine"],
    ["never whenItNeverRan", {}, "never"],
  ])) {
    test(name, () => assert.equal(verdict(job(fields)), expected));
  }
});

test("theLastRunIsNotYet whenThereIsNone", () => {
  const now = 100;

  assert.equal(ago(null, now), "not yet");
});

test("theLastRunIsAgo whenThereIsOne", () => {
  const now = 100000;
  const lastRun = 70000;

  assert.equal(ago(lastRun, now), "30s ago");
});

const NOW = 100;

test.describe("theNextRunIsSaid", () => {
  for (const [
    name,
    fields,
    expected,
  ] of /** @type {[string, object, string][]} */ ([
    ["due whenItsTimeHasPassed", { nextRunAt: 50 }, "due"],
    ["due whenItsTimeIsNow", { nextRunAt: 100 }, "due"],
    ["in whenItIsAhead", { nextRunAt: 30100 }, "in 30s"],
    ["notAgain whenItRanAndHasNoNext", { lastStartedAt: 1 }, "not again"],
    ["atStart whenItNeverRan", {}, "at start"],
  ])) {
    test(name, () => assert.equal(next(job(fields), NOW), expected));
  }
});

test("failedJobsComeFirstWithinTheirService whenTablesAreBuilt", () => {
  const jobs = [
    { id: "a", serves: "s1" },
    { id: "b", serves: "s2" },
    { id: "c", lastError: "boom", serves: "s1" },
  ];

  const built = tables(/** @type {never} */ (jobs));

  assert.deepEqual(
    built.map((table) => [table.group, table.jobs.map((one) => one.id)]),
    [
      ["s1", ["c", "a"]],
      ["s2", ["b"]],
    ],
  );
});

test("theNextRunCountsDown whenItIsAMinuteAhead", () => {
  const now = 100000;

  assert.equal(next(job({ nextRunAt: 160000 }), now), "in 1m");
});

test.describe("theRowShowsTheLastSummary", () => {
  for (const [
    name,
    fields,
    expected,
  ] of /** @type {[string, object, string][]} */ ([
    ["itsText whenTheRunAnswered", { summary: "3 stale" }, "3 stale"],
    ["nothing whenTheRunFailed", { lastError: "x", summary: "3 stale" }, ""],
    ["nothing whenThereIsNone", {}, ""],
  ])) {
    test(name, () => assert.equal(summaryOf(job(fields)), expected));
  }
});
