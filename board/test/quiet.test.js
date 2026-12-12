import { clear, mark, sayingOn } from "../ui/quiet.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const sweep = /** @type {never} */ ({ id: "sweep" });
const task = (/** @type {string} */ id, /** @type {number} */ statusSince) =>
  /** @type {never} */ ({ actions: [sweep], id, statusSince });

const SINCE = 100;
const MOVED = 200;

test("theVerbSaysItsAnswer whenItsPressChangedNothing", () => {
  mark(task("ABC-1", SINCE), sweep, "round unchanged");

  assert.equal(sayingOn(task("ABC-1", SINCE)).get("sweep"), "round unchanged");
});

test("theMarkIsGone whenTheCardsStateMoved", () => {
  mark(task("ABC-2", SINCE), sweep, "round unchanged");

  assert.equal(sayingOn(task("ABC-2", MOVED)).has("sweep"), false);
});

test("noVerbSpeaks whenTheTaskOffersNone", () => {
  const bare = /** @type {never} */ ({ id: "ABC-4", statusSince: 100 });

  assert.deepEqual([...sayingOn(bare)], []);
});

test("theMarkIsGone whenTheVerbIsPressedAgain", () => {
  mark(task("ABC-3", SINCE), sweep, "round unchanged");
  clear(task("ABC-3", SINCE), sweep);

  assert.equal(sayingOn(task("ABC-3", SINCE)).has("sweep"), false);
});
