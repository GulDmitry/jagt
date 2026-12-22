import assert from "node:assert/strict";
import { byName } from "../ui/projectorder.js";
import { test } from "node:test";

test("alphaIsFirst whenBetaIsRegisteredBeforeAlpha", () => {
  assert.deepEqual(byName(["beta", "alpha"]), ["alpha", "beta"]);
});

test("registeredListIsLeftUntouched whenProjectsAreSortedByName", () => {
  const registered = ["beta", "alpha"];

  byName(registered);

  assert.deepEqual(registered, ["beta", "alpha"]);
});
