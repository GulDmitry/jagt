import { href, label } from "../core/tasklink.js";
import assert from "node:assert/strict";
import { test } from "node:test";

test("linkOpensTheBoardFilteredToTheTask whenTheKeyNeedsEscaping", () => {
  assert.equal(href("ABC-42"), "?task=ABC-42");
  assert.equal(href("a b"), "?task=a%20b");
});

test("labelNamesAliasThenKey whenTheTaskHasBoth", () => {
  assert.equal(label({ alias: "p3", task: "ABC-42" }), "p3 ABC-42");
});

test("labelNamesTheKeyAlone whenTheTaskHasNoAlias", () => {
  assert.equal(label({ alias: "", task: "ABC-42" }), "ABC-42");
});
