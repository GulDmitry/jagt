import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

serveFiles({ "i18n/en.json": { "card.withheld.tip": "kept: {list}" } });
const { verbClass } = await import("../components/cardfacts.js");
const { statusTip } = await import("../components/facts.js");

/** @param {object} fields */
const task = (fields) => /** @type {never} */ (fields);

// scenario: deploy-on-approval/a-withheld-deploy
test("aVerbWearsWithheld whenTheTaskKeepsItBack", () => {
  assert.equal(verbClass(task({}), false, true), "withheld");
});

// scenario: deploy-on-approval/a-withheld-deploy
test("theStatusHoverNamesEveryKeptVerb whenTheTaskWithholdsTwo", () => {
  const held = task({ actions: [], withheld: ["deploy", "ship"] });

  assert.equal(statusTip(held, null).tip, "kept: deploy, ship");
});
