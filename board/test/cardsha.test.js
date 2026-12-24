import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

serveFiles({ "i18n/en.json": {} });
const { shaParts } = await import("../components/cardfacts.js");

const SHA = "0123456789abcdef0123456789abcdef01234567";

// scenario: board-workspace/a-commit-sha-shows-nine-characters
test("theShaShowsItsFirstNineCharacters whenTheQuestionNamesAFullOne", () => {
  const parts = shaParts(`pick ${SHA} or drop it`);

  assert.deepEqual(parts, [
    { full: "", text: "pick " },
    { full: SHA, text: "012345678" },
    { full: "", text: " or drop it" },
  ]);
});

// scenario: board-workspace/a-commit-sha-shows-nine-characters
test("theTextStaysWhole whenNoFullShaIsNamed", () => {
  const parts = shaParts("revert 0123456 or keep it");

  assert.deepEqual(parts, [{ full: "", text: "revert 0123456 or keep it" }]);
});
