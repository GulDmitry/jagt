import * as store from "../core/store.js";
import assert from "node:assert/strict";
import { test } from "node:test";

test("theBoardIsEmptyAndOff whenNothingWasLoaded", () => {
  assert.deepEqual(
    [
      store.tasks(),
      store.projects(),
      store.reach(),
      store.verbs(),
      store.branchStrategies(),
      store.phases(),
      store.autoReview(),
      store.jobs(),
      store.chips(),
    ],
    [[], [], [], [], [], [], { enabled: false, summary: "" }, null, []],
  );
});
