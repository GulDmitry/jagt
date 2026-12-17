import * as store from "../core/store.js";
import assert from "node:assert/strict";
import { test } from "node:test";

test("aTaskIsFoundByIdAlone whenAnotherTaskHasThatIdAsAlias", () => {
  store.set({
    tasks: JSON.parse(
      JSON.stringify([{ alias: "ABC-43", id: "ABC-42" }, { id: "ABC-43" }]),
    ),
  });

  assert.equal(store.taskById("ABC-43")?.id, "ABC-43");
  assert.equal(typeof store.taskById("ABC-99"), "undefined");
});

test("theFirstAliaslessTaskIsFound whenTheNameIsEmpty", () => {
  store.set({
    tasks: JSON.parse(
      JSON.stringify([{ alias: "login", id: "ABC-42" }, { id: "ABC-43" }]),
    ),
  });

  assert.equal(store.taskFor("")?.id, "ABC-43");
});

test("noVerbIsOffered whenItFeedsAnotherTab", () => {
  store.set(
    JSON.parse(
      JSON.stringify({
        offers: { "ABC-42": ["ship"] },
        verbs: [{ id: "ship", part: "review" }],
      }),
    ),
  );

  assert.equal(
    typeof store.offerFor(/** @type {never} */ ({ id: "ABC-42" }), "plan"),
    "undefined",
  );
});
