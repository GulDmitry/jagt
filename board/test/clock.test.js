import assert from "node:assert/strict";
import { now } from "../core/clock.js";
import { test } from "node:test";

const NOON = Date.parse("2026-11-17T12:00:00Z");

test("theClockReadsTheMachineClock whenTimeIsFixed", (context) => {
  context.mock.timers.enable({ apis: ["Date"], now: NOON });

  assert.equal(now(), NOON);
});
