import { files, original } from "../viewer/patch.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const MODIFIED = [
  "diff --git a/src/a.txt b/src/a.txt",
  "index 111..222 100644",
  "--- a/src/a.txt",
  "+++ b/src/a.txt",
  "@@ -1,3 +1,3 @@",
  " one",
  "-two",
  "+TWO",
  " three",
].join("\n");

test("textBeforeIsRebuilt whenAHunkReplacesALine", () => {
  const [one] = files(MODIFIED);

  assert.equal(original("one\nTWO\nthree", one.hunks), "one\ntwo\nthree");
});

test("textBeforeKeepsLinesBetweenHunks whenTwoHunksChange", () => {
  const hunks = [
    { count: 1, lines: ["-a", "+A"], start: 1 },
    { count: 1, lines: ["-d", "+D"], start: 4 },
  ];

  assert.equal(original("A\nb\nc\nD\ne", hunks), "a\nb\nc\nd\ne");
});

test("textBeforeLacksTheAddedLines whenAHunkOnlyAdds", () => {
  const hunks = [{ count: 1, lines: ["+x"], start: 1 }];

  assert.equal(original("x\nrest", hunks), "rest");
});

test("textBeforeHasTheDeletedLine whenAHunkOnlyDeletes", () => {
  const hunks = [{ count: 0, lines: ["-y"], start: 1 }];

  assert.equal(original("a\nb", hunks), "a\ny\nb");
});
