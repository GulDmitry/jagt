import { broken, parse, read } from "../core/logline.js";
import assert from "node:assert/strict";
import { test } from "node:test";

test("newestEntryComesFirst whenTheLogIsWrittenOldestFirst", () => {
  const { entries } = parse(
    "2026-11-25 09:00:01Z INFO moved ABC-42\n2026-11-25 09:00:02Z WARN refused ABC-42",
  );

  assert.deepEqual(
    entries.map((entry) => entry.text),
    [["refused ABC-42"], ["moved ABC-42"]],
  );
});

test("timeIsTheClockInUtc whenTheLineCarriesADateAndAZone", () => {
  const { entries } = parse("2026-11-25 09:00:01Z INFO moved");

  const [{ time }] = entries;

  assert.equal(time, "09:00:01");
});

test("timeIsTheClockInUtc whenTheLineCarriesOnlyMonthAndDay", () => {
  const { entries } = parse("11-25 09:00:01 ERROR failed");

  const [{ level, time }] = entries;

  assert.deepEqual([time, level], ["09:00:01", "ERROR"]);
});

test("timeIsTheClockInUtc whenTheLineCarriesOnlyTheClock", () => {
  const { entries } = parse("09:00:01 INFO saved");

  const [{ text, time }] = entries;

  assert.deepEqual([time, text], ["09:00:01", ["saved"]]);
});

test("lineBelongsToItsEntry whenItDoesNotStartOne", () => {
  const { entries } = parse(
    "09:00:01 INFO first\n  wrapped\n09:00:02 INFO next",
  );

  const [, { text }] = entries;

  assert.deepEqual(text, ["first", "  wrapped"]);
});

test("headHoldsWhatPrecedesTheFirstEntry whenTheReportOpensWithAHeading", () => {
  const { head, entries } = parse(
    "the last 1 lines (UTC):\n09:00:01 INFO saved",
  );

  assert.deepEqual(
    { count: entries.length, head },
    { count: 1, head: ["the last 1 lines (UTC):"] },
  );
});

test("seqCountsFromTheOldest whenEntriesArrive", () => {
  const { entries } = parse("09:00:01 INFO a\n09:00:02 INFO b");

  assert.deepEqual(
    entries.map(({ seq }) => ({ seq })),
    [{ seq: 1 }, { seq: 0 }],
  );
});

test("onlyWarnAndErrorAreBroken whenLevelsAreAsked", () => {
  assert.deepEqual(["INFO", "WARN", "ERROR", "DEBUG"].map(broken), [
    false,
    true,
    true,
    false,
  ]);
});

test("rowNamesItsTask whenTheBoardKeptTheTaskBesideTheMessage", () => {
  const { entries } = read({
    rows: [
      {
        about: { alias: "p3", task: "ABC-42" },
        level: "ERROR",
        message: "sweep: read failed",
        time: "09:00:01",
      },
    ],
    said: "",
  });

  const [{ about, text }] = entries;

  assert.deepEqual(
    [about, text],
    [{ alias: "p3", task: "ABC-42" }, ["sweep: read failed"]],
  );
});

test("rowNamesNoTask whenAServerLineStartsWithAngleBrackets", () => {
  const { entries } = parse("09:00:01 INFO ⟨p3 ABC-42⟩ started");

  const [{ about }] = entries;

  assert.equal(about, null);
});

test("newestRowComesFirst whenTheBoardKeptRowsOldestFirst", () => {
  const { entries } = read({
    rows: [
      { about: null, level: "INFO", message: "first", time: "09:00:01" },
      { about: null, level: "INFO", message: "second", time: "09:00:02" },
    ],
    said: "",
  });

  assert.deepEqual(
    entries.flatMap((entry) => entry.text),
    ["second", "first"],
  );
});

test("rowIsRead whenTheBoardKeptNoRows", () => {
  const { entries } = read({ said: "09:00:01 INFO saved" });

  assert.deepEqual(
    entries.flatMap((entry) => entry.text),
    ["saved"],
  );
});
