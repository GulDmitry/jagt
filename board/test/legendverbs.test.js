import * as store from "../core/store.js";
import { firstOffered, verbKeyActions } from "../ui/legend/offeredverbs.js";
import assert from "node:assert/strict";
import { test } from "node:test";

/** @param {object[]} actions */
const taskOffering = (...actions) => /** @type {never} */ ({ actions });

test("noSampleIsDrawn whenNoTaskOffersAKeyedVerb", () => {
  const tasks = [taskOffering({ id: "done", label: "Done" }), taskOffering()];

  assert.equal(
    typeof firstOffered(tasks, (action) => Boolean(action.key)),
    "undefined",
  );
});

test("theSampleIsTheFirstKeyedVerbAnyTaskOffers whenFocusIsWithdrawn", () => {
  const tasks = [
    taskOffering({ id: "done", label: "Done" }),
    taskOffering(
      { id: "diff", key: "d", label: "Diff" },
      { id: "x", key: "x" },
    ),
  ];

  assert.deepEqual(
    firstOffered(tasks, (action) => Boolean(action.key)),
    { id: "diff", key: "d", label: "Diff" },
  );
});

test("aTaskWithoutActionsOffersNoSample whenItIsBare", () => {
  assert.equal(
    typeof firstOffered([/** @type {never} */ ({ id: "ABC-1" })], () => true),
    "undefined",
  );
});

test("theKeyedAndTheApartVerbsAreTheOnesCardsOffer whenFocusIsWithdrawn", () => {
  store.set({
    tasks: [
      taskOffering({ id: "diff", key: "d", label: "Diff" }),
      taskOffering({ apart: true, id: "done", label: "Done" }),
    ],
  });

  assert.deepEqual(
    verbKeyActions().map((action) => action.id),
    ["diff", "done"],
  );
});

test("noVerbKeySampleIsDrawn whenNoCardOffersAKeyedOrApartVerb", () => {
  store.set({ tasks: [taskOffering({ id: "stop", label: "Stop" })] });

  assert.deepEqual(verbKeyActions(), []);
});
