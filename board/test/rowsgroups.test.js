import { grouped, rowClass } from "../components/rows.js";
import assert from "node:assert/strict";
import { test } from "node:test";

/** @param {object} fields */
const task = (fields) => /** @type {never} */ (fields);

test("yoursComeFirstThenTheRest whenOneProject", () => {
  const tasks = [
    { attention: "OPTIONAL", id: "1", project: "b" },
    { attention: "REQUIRED", id: "2", project: "a" },
  ];

  const groups = grouped(/** @type {never} */ (tasks), false);

  assert.deepEqual(
    groups.map((group) => [group.name, group.tasks.map((one) => one.id)]),
    [
      ["list.yours", ["2"]],
      ["list.rest", ["1"]],
    ],
  );
});

test("theRestIsUnnamed whenNothingIsYours", () => {
  const tasks = [{ attention: "OPTIONAL", id: "1", project: "b" }];

  const groups = grouped(/** @type {never} */ (tasks), false);

  assert.deepEqual(groups, [{ kind: "project", name: "", tasks }]);
});

test("theRestSplitsByProjectName whenProjectsAreMany", () => {
  const tasks = [
    { attention: "OPTIONAL", id: "1", project: "b" },
    { attention: "OPTIONAL", id: "2", project: "a" },
    { attention: "REQUIRED", id: "3", project: "b" },
  ];

  const groups = grouped(/** @type {never} */ (tasks), true);

  assert.deepEqual(
    groups.map((group) => [
      group.name,
      group.kind,
      group.tasks.map((one) => one.id),
    ]),
    [
      ["list.yours", "yours", ["3"]],
      ["a", "project", ["2"]],
      ["b", "project", ["1"]],
    ],
  );
});

test("aTaskWithoutProjectFollowsTheProjectGroups whenProjectsAreMany", () => {
  const tasks = [
    { attention: "OPTIONAL", id: "1", project: null },
    { attention: "OPTIONAL", id: "2", project: "b" },
    { attention: "OPTIONAL", id: "3", project: "a" },
  ];

  const groups = grouped(/** @type {never} */ (tasks), true);

  assert.deepEqual(
    groups.map((group) => [group.name, group.tasks.map((one) => one.id)]),
    [
      ["a", ["3"]],
      ["b", ["2"]],
      ["", ["1"]],
    ],
  );
});

test("aFlaggedRowLeadsItsGroup whenTheFlagHoldsIt", () => {
  const tasks = [
    { attention: "OPTIONAL", id: "1", project: "a" },
    { attention: "OPTIONAL", id: "2", project: "a" },
  ];

  const groups = grouped(
    /** @type {never} */ (tasks),
    false,
    (/** @type {{ id: string }} */ one) => one.id === "2",
  );

  const [group] = groups;

  assert.deepEqual(
    group.tasks.map((one) => one.id),
    ["2", "1"],
  );
});

test("theTaskIsMarkedFlagged whenTheFlagHoldsIt", () => {
  const tasks = [{ attention: "OPTIONAL", id: "1", project: "a" }];

  const groups = grouped(/** @type {never} */ (tasks), false, () => true);

  const [
    {
      tasks: [row],
    },
  ] = groups;

  assert.equal(row.flagged, true);
});

test("theTaskIsNotMarked whenTheFlagIsCleared", () => {
  const tasks = [{ attention: "OPTIONAL", id: "1", project: "a" }];

  const groups = grouped(/** @type {never} */ (tasks), false, () => false);

  const [
    {
      tasks: [row],
    },
  ] = groups;

  assert.equal(typeof row.flagged, "undefined");
});

test("theRowIsFlagged whenTheTaskIsFlagged", () => {
  const row = rowClass(
    task({ attention: "REQUIRED", flagged: true, owner: "HUMAN" }),
    false,
  );

  assert.equal(row, "row human flagged");
});

test("noGroupIsShown whenNothingIsShown", () => {
  assert.deepEqual(grouped([], false), []);
});
