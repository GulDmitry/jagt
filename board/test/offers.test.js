import * as store from "../core/store.js";
import { blockedOn, offersOn } from "../ui/offers.js";
import assert from "node:assert/strict";
import { hold } from "../ui/inflight.js";
import { test } from "node:test";

const task = /** @type {never} */ ({
  actions: [{ id: "ship" }, { id: "stop" }],
  id: "ABC-42",
});

test("onlyKnownVerbsAreOffered whenTheTaskHasOffersForUnknownOnes", () => {
  store.set({
    offers: { "ABC-42": ["replies", "gone"] },
    verbs: JSON.parse(
      JSON.stringify([{ hint: "read", id: "replies", part: "round" }]),
    ),
  });

  assert.deepEqual(offersOn(task), [
    { hint: "read", id: "replies", part: "round" },
  ]);
});

test("everyWritingVerbIsBlocked whenOneWritingPressIsInFlight", () => {
  hold(task, /** @type {never} */ ({ id: "ship" }));

  assert.deepEqual([...blockedOn(task)], ["ship", "stop"]);
});

test("noVerbIsBlocked whenTheTaskOffersNoActions", () => {
  const bare = /** @type {never} */ ({ id: "ABC-43" });

  assert.deepEqual([...blockedOn(bare)], []);
});
