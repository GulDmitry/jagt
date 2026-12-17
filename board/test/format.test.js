import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

const FILES = { "i18n/en.json": { "stop.at": "stopped {at}" } };
serveFiles(FILES);
const { bothNames, countdown, duration } = await import("../core/format.js");

/** @type {{millis: number, shown: string}[]} */
const SPANS = [
  { millis: 0, shown: "0m" },
  { millis: -5000, shown: "0m" },
  { millis: 59999, shown: "0m" },
  { millis: 60000, shown: "1m" },
  { millis: 3540000, shown: "59m" },
  { millis: 3600000, shown: "1h" },
  { millis: 86340000, shown: "23h" },
  { millis: 86400000, shown: "1d" },
  { millis: 172800000, shown: "2d" },
];

SPANS.forEach(({ millis, shown }) =>
  test(`durationReads ${shown} whenTheSpanIs${millis}Millis`, () => {
    assert.equal(duration(millis), shown);
  }),
);

/** @type {{millis: number, shown: string}[]} */
const WAITS = [
  { millis: 0, shown: "0s" },
  { millis: -1000, shown: "0s" },
  { millis: 59999, shown: "59s" },
  { millis: 60000, shown: "1m" },
  { millis: 61000, shown: "2m" },
  { millis: 600000, shown: "10m" },
  { millis: 3540000, shown: "59m" },
  { millis: 3600000, shown: "1h" },
  { millis: 3660000, shown: "2h" },
];

WAITS.forEach(({ millis, shown }) =>
  test(`countdownReads ${shown} whenTheWaitIs${millis}Millis`, () => {
    assert.equal(countdown(millis), shown);
  }),
);

test("bothNamesJoinAliasAndId whenTheTaskHasAnAlias", () => {
  assert.equal(bothNames({ alias: "login", id: "ABC-42" }), "login · ABC-42");
});

test("onlyTheIdIsShown whenTheTaskHasNoAlias", () => {
  assert.equal(bothNames({ id: "ABC-42" }), "ABC-42");
});
