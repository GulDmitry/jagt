import { mock, test } from "node:test";
import assert from "node:assert/strict";
import { byAlias } from "../ui/aliasorder.js";

test("p2SortsBeforeP10 whenAliasesAreOrderedByNumber", () => {
  const tasks = [
    { alias: "p10", id: "a" },
    { alias: "p2", id: "b" },
  ];

  assert.deepEqual(
    byAlias(/** @type {never} */ (tasks)).map((task) => task.id),
    ["b", "a"],
  );
});

test("aliaslessTasksSortLast whenSomeTasksHaveNoAlias", () => {
  const tasks = [{ id: "a" }, { alias: "p1", id: "b" }];

  assert.deepEqual(
    byAlias(/** @type {never} */ (tasks)).map((task) => task.id),
    ["b", "a"],
  );
});

test("inputIsLeftUntouched whenTasksAreSortedByAlias", () => {
  const tasks = [
    { alias: "p2", id: "a" },
    { alias: "p1", id: "b" },
  ];

  byAlias(/** @type {never} */ (tasks));

  assert.deepEqual(
    tasks.map((task) => task.id),
    ["a", "b"],
  );
});

test("orderIsKept whenTwoTasksHaveNoAlias", () => {
  const tasks = [{ id: "a" }, { id: "b" }];

  assert.deepEqual(
    byAlias(/** @type {never} */ (tasks)).map((task) => task.id),
    ["a", "b"],
  );
});

test("englishOrderIsAsked whenTwoAliasesAreCompared", () => {
  const tied = 0;
  const compared = mock.method(String.prototype, "localeCompare", () => tied);
  const tasks = [{ alias: "p2" }, { alias: "p10" }];

  byAlias(/** @type {never} */ (tasks));

  compared.mock.restore();
  const [
    {
      arguments: [, locale],
    },
  ] = compared.mock.calls;
  assert.equal(locale, "en");
});
