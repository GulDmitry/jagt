import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

const FILES = {
  "i18n/en.json": {
    "meta.approved": "approved",
    "meta.checks": "checks {said}",
    "meta.checks.unread": "unread",
    "meta.live": "live",
    "meta.not-approved": "not approved",
    "meta.request.opened": "opened {at}",
    "meta.request.undated": "undated",
    "meta.shipped": "shipped {n} times",
    "meta.unverified": "not verified: {checks}",
  },
};
serveFiles(FILES);
const { requestLines, shownRepos, statusTip } =
  await import("../components/facts.js");

/** @param {object} fields */
const task = (fields) => /** @type {never} */ (fields);

const OPENED_AT = 1763370300000;
const UNDATED = 0;

test("theApprovalAndShipsAreNamed whenTheRequestWasShippedTwice", () => {
  const lines = requestLines(
    task({
      approved: true,
      history: [
        { status: "SHIPPING" },
        { status: "SHIPPING" },
        { status: "X" },
      ],
      pipeline: "GREEN",
    }),
    OPENED_AT,
    null,
  );

  assert.deepEqual(lines, [
    "opened 17 Nov 2025, 09:05 UTC",
    "approved",
    "shipped 2 times",
  ]);
});

test("noShipIsNamed whenTheRequestWasShippedOnce", () => {
  const lines = requestLines(
    task({ history: [{ status: "SHIPPING" }], pipeline: "GREEN" }),
    UNDATED,
    null,
  );

  assert.deepEqual(lines, ["undated"]);
});

test("theChecksAreSaid whenNoDotShowsThem", () => {
  const lines = requestLines(
    task({ history: [], pipeline: "NONE", pipelineSaid: "skipped" }),
    UNDATED,
    { line: "watching" },
  );

  assert.deepEqual(lines, ["undated", "checks skipped", "watching"]);
});

test("theChecksAreUnread whenNothingSaidThem", () => {
  const lines = requestLines(
    task({ history: [], pipeline: "NONE" }),
    UNDATED,
    null,
  );

  assert.deepEqual(lines, ["undated", "checks unread"]);
});

test("theRequestIsNotApproved whenTheTaskSaysSo", () => {
  const lines = requestLines(
    task({ approved: false, history: [], pipeline: "RED" }),
    OPENED_AT,
    null,
  );

  assert.deepEqual(lines, ["opened 17 Nov 2025, 09:05 UTC", "not approved"]);
});

test("theWorkIsLive whenDeployedWithoutADeployVerb", () => {
  const status = statusTip(
    task({ actions: [{ id: "a" }], deployed: true, waiting: "for CI" }),
    { line: "stalled" },
  );

  assert.deepEqual(status, {
    live: true,
    tip: "stalled\n\nfor CI\n\nlive",
  });
});

test("theWorkIsNotLive whenOneVerbDeploysItAgain", () => {
  const status = statusTip(
    task({
      actions: [{ id: "a" }, { again: true, id: "d" }],
      deployed: true,
    }),
    null,
  );

  assert.deepEqual(status, { live: false, tip: "" });
});

test("theChecksNobodyRanAreTold whenTheTaskCarriesThem", () => {
  const status = statusTip(
    task({ deployed: false, unverified: ["lint", "sonar"] }),
    null,
  );

  assert.deepEqual(status, { live: false, tip: "not verified: lint, sonar" });
});

test("theCardNamesOnlyTheProjectsWithARequest whenOneOfTwoHasOne", () => {
  const shown = shownRepos(
    task({
      repos: [
        { project: "alpha" },
        { project: "beta", reviewRequestUrl: "https://host/beta/1" },
      ],
    }),
  );

  assert.deepEqual(
    shown.map((repo) => repo.project),
    ["beta"],
  );
});

test("theCardNamesEveryProject whenNoneHasARequestYet", () => {
  const shown = shownRepos(
    task({ repos: [{ project: "alpha" }, { project: "beta" }] }),
  );

  assert.deepEqual(
    shown.map((repo) => repo.project),
    ["alpha", "beta"],
  );
});
