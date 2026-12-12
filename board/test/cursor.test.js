import { current, nextRequiredTarget, stepTarget } from "../ui/cursor.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const LIST = /** @type {never[]} */ ([
  { alias: "p1", attention: "NONE", id: "a" },
  { alias: "p2", attention: "REQUIRED", id: "b" },
  { alias: "p3", attention: "REQUIRED", id: "c" },
]);

test("chosenTaskIsCurrent whenItIsStillShown", () => {
  assert.equal(current(LIST, "c", null)?.id, "c");
});

test("linkedAliasIsCurrent whenNothingWasChosen", () => {
  assert.equal(current(LIST, null, "p1")?.id, "a");
});

test("firstWaitingTaskIsCurrent whenTheChoiceLeftTheView", () => {
  assert.equal(current(LIST, "gone", null)?.id, "b");
});

test("firstWaitingTaskIsCurrent whenTheChoiceLeftTheViewAndAnAliasIsLinked", () => {
  assert.equal(current(LIST, "gone", "p3")?.id, "b");
});

test("linkedAliasPicksItsTask whenAnotherTaskComesFirst", () => {
  assert.equal(current(LIST, null, "p3")?.id, "c");
});

test("linkedIdPicksItsTask whenAnotherTaskComesFirst", () => {
  assert.equal(current(LIST, null, "c")?.id, "c");
});

test("noTaskIsCurrent whenNothingIsShown", () => {
  assert.equal(current([], null, null), null);
});

const FORWARD = 1;
const BACKWARD = -1;

test("stepStopsAtTheEnds whenWalkingPastThem", () => {
  assert.equal(stepTarget(LIST, "c", FORWARD), "c");
  assert.equal(stepTarget(LIST, "a", BACKWARD), "a");
  assert.equal(stepTarget(LIST, "a", FORWARD), "b");
});

test("stepMovesOneTask whenWalkingInsideTheList", () => {
  assert.equal(stepTarget(LIST, "b", FORWARD), "c");
  assert.equal(stepTarget(LIST, "b", BACKWARD), "a");
});

test("noStepTarget whenTheListIsEmpty", () => {
  const absent = [].pop();

  assert.equal(typeof stepTarget([], absent, FORWARD), "undefined");
});

test("nextRequiredWraps whenNoneWaitsAfterTheCursor", () => {
  assert.equal(nextRequiredTarget(LIST, "c"), "b");
  assert.equal(nextRequiredTarget(LIST, "a"), "b");
});

test("nextRequiredSkipsTheCursor whenWaitingTasksLieOnBothSides", () => {
  assert.equal(nextRequiredTarget(LIST, "b"), "c");
});

test("noRequiredTarget whenTheListIsEmpty", () => {
  const absent = [].pop();

  assert.equal(typeof nextRequiredTarget([], absent), "undefined");
});

test("firstWaitingTaskIsCurrent whenNothingIsLinkedAndATaskHasANullAlias", () => {
  const list = /** @type {never[]} */ ([
    { alias: null, attention: "NONE", id: "a" },
    { alias: "p2", attention: "REQUIRED", id: "b" },
  ]);

  assert.equal(current(list, null, null)?.id, "b");
});
