import assert from "node:assert/strict";
import { byAlias } from "../ui/aliasorder.js";
import { test } from "node:test";

test("aliasesAreAscending whenTheyArriveDescending", () => {
  const tasks = [
    { alias: "p3", id: "c" },
    { alias: "p1", id: "a" },
    { alias: "p2", id: "b" },
  ];

  assert.deepEqual(
    byAlias(/** @type {never} */ (tasks)).map((task) => task.id),
    ["a", "b", "c"],
  );
});

test("aliaslessTasksKeepTheirOrder whenNoneHasAnAlias", () => {
  const tasks = [{ id: "x" }, { id: "y" }, { id: "z" }];

  assert.deepEqual(
    byAlias(/** @type {never} */ (tasks)).map((task) => task.id),
    ["x", "y", "z"],
  );
});
