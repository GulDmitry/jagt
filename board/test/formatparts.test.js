import { diffLineClass, originLabel } from "../core/format.js";
import assert from "node:assert/strict";
import { reportParts } from "../core/reportparts.js";
import { test } from "node:test";

test("anEmptyLabelIsGiven whenTheStepHasNoOrigin", () => {
  assert.equal(originLabel({}), "");
});

test("anHttpAddressBecomesALink whenItIsNotHttps", () => {
  assert.deepEqual(reportParts("http://example.org/a"), [
    {
      href: "http://example.org/a",
      kind: "link",
      text: "http://example.org/a",
    },
    { kind: "text", text: "" },
  ]);
});

test("everyTrailingPunctuationStaysOutOfTheLink whenTheAddressEndsInSeveral", () => {
  assert.deepEqual(reportParts("see https://example.org/a?!"), [
    { kind: "text", text: "see " },
    {
      href: "https://example.org/a",
      kind: "link",
      text: "https://example.org/a",
    },
    { kind: "text", text: "?!" },
  ]);
});

test("noVerdictIsMade whenTheNumberedHeadIsNotAtTheLineStart", () => {
  assert.deepEqual(reportParts("see 3 · FIXED · done"), [
    { kind: "text", text: "see 3 · FIXED · done" },
  ]);
});

test("aMultiDigitNumberHeadsAVerdict whenTheRoundIsAboveNine", () => {
  const [{ kind }] = reportParts("12 · FIXED · done");

  assert.equal(kind, "block");
});

test("noQuoteIsMade whenTheAngleBracketIsMidLine", () => {
  assert.deepEqual(reportParts("a > b"), [{ kind: "text", text: "a > b" }]);
});

test("anIndentedLineIsAQuote whenTheAngleBracketFollowsSpaces", () => {
  const [{ kind }] = reportParts("  > said");

  assert.equal(kind, "quote");
});

test("everyIdBecomesATaskPart whenSeveralTasksAreOnTheBoard", () => {
  assert.deepEqual(reportParts("ABC-42 and ABC-43", ["ABC-42", "ABC-43"]), [
    { kind: "text", text: "" },
    { kind: "task", text: "ABC-42" },
    { kind: "text", text: " and " },
    { kind: "task", text: "ABC-43" },
    { kind: "text", text: "" },
  ]);
});

test("aLinkStaysALink whenItsAddressContainsATaskId", () => {
  assert.deepEqual(reportParts("https://example.org/ABC-42", ["ABC-42"]), [
    {
      href: "https://example.org/ABC-42",
      kind: "link",
      text: "https://example.org/ABC-42",
    },
    { kind: "text", text: "" },
  ]);
});

test.describe("aDiffLineIsClassedByItsMark", () => {
  for (const [line, expected] of [
    ["+++ b/a", "muted"],
    ["@@ -1 +1 @@", "muted"],
    ["+added", "changed"],
    ["-gone", "removed"],
    [" same", ""],
  ]) {
    test(`${JSON.stringify(line)} is ${expected || "plain"}`, () =>
      assert.equal(diffLineClass(line), expected));
  }
});
