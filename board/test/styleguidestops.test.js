import assert from "node:assert/strict";
import { stopCards } from "../styleguide/stops.js";
import { test } from "node:test";

const tasks = stopCards.map(({ props }) => /** @type {any} */ (props.task));

test("noStopCardTitleRepeatsItsCause whenTheStopsAreBuilt", () => {
  assert.deepEqual(
    tasks.filter((task) => task.title.includes(task.stop.reason)),
    [],
  );
});

test("everyLiftStopSaysWhatLiftingDoes whenTheStopsAreBuilt", () => {
  const hints = tasks.map(
    (task) =>
      task.actions.find((/** @type {any} */ action) => action.id === "lift")
        .hint,
  );

  assert.deepEqual(
    hints.filter((hint) => !hint.includes("may move it again")),
    [],
  );
});
