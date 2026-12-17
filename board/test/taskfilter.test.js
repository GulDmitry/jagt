import { byPhases, byText } from "../ui/taskfilter.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const TASKS = /** @type {never[]} */ ([
  { alias: "p1", id: "ABC-42", phase: "build", title: "Fix Login" },
  { id: "ABC-43", phase: "review", title: "Docs" },
]);

test("textMatchesAliasIdOrTitle whenTheNeedleIsTypedInAnyCase", () => {
  assert.deepEqual(
    byText(TASKS, " LOGIN ").map((task) => task.id),
    ["ABC-42"],
  );
  assert.deepEqual(
    byText(TASKS, "abc-43").map((task) => task.id),
    ["ABC-43"],
  );
});

test("everyTaskStays whenTheTextIsBlank", () => {
  assert.deepEqual({ count: byText(TASKS, "   ").length }, { count: 2 });
});

test("tasksOfAnySelectedPhaseStay whenSeveralPhasesAreChosen", () => {
  assert.deepEqual(
    { count: byPhases(TASKS, new Set(["build", "review"])).length },
    { count: 2 },
  );
  assert.deepEqual(
    byPhases(TASKS, new Set(["review"])).map(
      (task) => /** @type {{ id: string }} */ (task).id,
    ),
    ["ABC-43"],
  );
});

test("everyTaskStays whenNoPhaseIsChosen", () => {
  assert.deepEqual({ count: byPhases(TASKS, new Set()).length }, { count: 2 });
});
