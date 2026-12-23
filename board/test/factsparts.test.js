import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

serveFiles({ "i18n/en.json": {} });
const { statusTip } = await import("../components/facts.js");

/** @param {object} fields */
const task = (fields) => /** @type {never} */ (fields);

test("eachPartLineIsListed whenTheTaskHoldsParts", () => {
  const status = statusTip(
    task({
      deployed: false,
      parts: ["part p1 (api) works", "part p2 (web) asks you"],
    }),
    null,
  );

  assert.deepEqual(status, {
    live: false,
    tip: "part p1 (api) works\npart p2 (web) asks you",
  });
});
