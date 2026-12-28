import assert from "node:assert/strict";
import { grouped } from "../components/rows.js";
import { test } from "node:test";

// scenario: board-workspace/a-task-is-shelved-and-taken-back
test("aShelvedTaskLeavesItsGroupForTheShelfAtTheEnd whenTheServerSaysShelved", () => {
  const tasks = [
    { attention: "OPTIONAL", id: "1", project: "a", shelved: true },
    { attention: "OPTIONAL", id: "2", project: "a" },
    { attention: "OPTIONAL", id: "3", project: "b", shelved: true },
  ];

  const groups = grouped(/** @type {never} */ (tasks), true);

  assert.deepEqual(
    groups.map((group) => [group.kind, group.tasks.map((one) => one.id)]),
    [
      ["project", ["2"]],
      ["shelf", ["1", "3"]],
    ],
  );
});

// scenario: board-workspace/a-task-is-shelved-and-taken-back
test("aTaskReturnsToItsOwnGroup whenItIsTakenBackFromTheShelf", () => {
  const tasks = [
    { attention: "OPTIONAL", id: "1", project: "a", shelved: false },
    { attention: "OPTIONAL", id: "2", project: "a" },
  ];

  const groups = grouped(/** @type {never} */ (tasks), true);

  assert.deepEqual(
    groups.map((group) => [group.kind, group.tasks.map((one) => one.id)]),
    [["project", ["1", "2"]]],
  );
});
