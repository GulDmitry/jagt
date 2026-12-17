import {
  dayAndMinutes,
  full,
  minutes,
  sameDay,
  stamp,
  withSeconds,
} from "../core/time.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const MORNING = Date.parse("2026-11-17T09:05:07Z");
const HOUR = 3600000;
const DAY = 86400000;

test("secondsAreShownInUtc whenAnInstantIsFormattedWithSeconds", () => {
  assert.equal(withSeconds(MORNING), "09:05:07");
});

test("minutesAreShownInUtc whenAnInstantIsFormattedWithMinutes", () => {
  assert.equal(minutes(MORNING), "09:05");
});

test("dayAndMinutesAreShownInUtc whenAnInstantIsFormattedWithItsDay", () => {
  assert.equal(dayAndMinutes(MORNING), "17 Nov, 09:05");
});

test("fullTimeNamesTheYearAndUtc whenAnInstantIsFormattedInFull", () => {
  assert.equal(full(MORNING), "17 Nov 2026, 09:05 UTC");
});

test("fullTimeAcceptsADate whenTheInstantIsADateObject", () => {
  assert.equal(full(new Date(MORNING)), "17 Nov 2026, 09:05 UTC");
});

test("twoInstantsShareADay whenBothFallBetweenUtcMidnights", () => {
  assert.equal(
    sameDay(
      Date.parse("2026-11-17T00:00:00Z"),
      Date.parse("2026-11-17T23:59:00Z"),
    ),
    true,
  );
});

test("twoInstantsDoNotShareADay whenUtcMidnightSeparatesThem", () => {
  assert.equal(
    sameDay(
      Date.parse("2026-11-17T23:59:00Z"),
      Date.parse("2026-11-18T00:00:00Z"),
    ),
    false,
  );
});

test("onlyTheMinutesAreShown whenTheStepIsFromTheSameDay", () => {
  assert.equal(stamp(MORNING, MORNING + HOUR), "09:05");
});

test("theDayIsShownToo whenTheStepIsFromAnEarlierDay", () => {
  assert.equal(stamp(MORNING, MORNING + DAY), "17 Nov, 09:05");
});
