import { dockOf, optionsOf } from "../components/panefacts.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const card = (/** @type {object} */ task) => /** @type {never} */ ({ task });

// scenario: board-workspace/the-message-line-stands-under-the-question
test("theDockStandsUnderTheQuestion whenTheTaskAsksTheHuman", () => {
  const dock = dockOf("overview", card({ asking: true, owner: "YOU" }), null, {
    held: true,
  });

  assert.equal(dock.under, true);
});

// scenario: board-workspace/the-message-line-stands-under-the-question
test("theDockStaysAtTheFoot whenTheTaskAsksNothing", () => {
  const dock = dockOf("overview", card({ owner: "YOU" }), null, { held: true });

  assert.equal(dock.under, false);
});

// scenario: board-workspace/options-stand-as-chips-under-the-question
test("theChipsMarkThePick whenTheSessionOfferedThreeAndFive", () => {
  const chips = optionsOf(
    /** @type {never} */ ({ options: ["3", "5"], pick: "5" }),
  );

  assert.deepEqual(chips, [
    { picked: false, text: "3" },
    { picked: true, text: "5" },
  ]);
});

// scenario: board-workspace/options-stand-as-chips-under-the-question
test("noChipStands whenTheSessionOfferedNoOption", () => {
  assert.deepEqual(optionsOf(/** @type {never} */ ({ pick: "5" })), []);
});
