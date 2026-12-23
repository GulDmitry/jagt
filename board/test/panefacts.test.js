import { dockOf, editorVerb, sessionVerbs } from "../components/panefacts.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const card = (/** @type {object} */ task) => /** @type {never} */ ({ task });

test("theDockIsOff whenTheNamedWindowIsNotHeld", () => {
  const dock = dockOf(
    "session",
    card({ actions: [], owner: "HUMAN" }),
    { held: false },
    {},
  );

  assert.equal(dock.off, true);
});

test("theDockSendsToTheNamedWindow whenAWindowIsChosen", () => {
  const dock = dockOf(
    "session",
    card({ actions: [{ id: "run" }], owner: "HUMAN" }),
    { held: false, name: "w1" },
    {},
  );

  assert.deepEqual([dock.named, dock.off, dock.canRun], ["w1", false, false]);
});

test("theRunButtonShows whenNoWindowIsNamedAndTheTaskRuns", () => {
  const dock = dockOf(
    "session",
    card({ actions: [{ id: "run" }], owner: "HUMAN" }),
    { held: true },
    {},
  );

  assert.equal(dock.canRun, true);
});

test("theDockIsOff whenThePeekIsNotHeldOutsideTheSession", () => {
  const dock = dockOf("overview", card({ owner: "HUMAN" }), null, {
    held: false,
  });

  assert.deepEqual([dock.off, dock.named], [true, null]);
});

test("thePeekLineShows whenAnAgentOwnsTheTaskOutsideTheSession", () => {
  const dock = dockOf("overview", card({ owner: "AGENT" }), null, {
    held: true,
    line: "working",
  });

  assert.equal(dock.line, "working");
});

test("noPeekLineShows whenTheHumanOwnsTheTask", () => {
  const dock = dockOf("overview", card({ owner: "HUMAN" }), null, {
    held: true,
    line: "working",
  });

  assert.equal(dock.line, "");
});

test("theRunButtonIsHidden whenTheTaskHasOnlyOtherVerbs", () => {
  const dock = dockOf(
    "session",
    card({ actions: [{ id: "ship" }, { id: "stop" }], owner: "HUMAN" }),
    { held: true },
    {},
  );

  assert.equal(dock.canRun, false);
});

test("theRunButtonShows whenAnotherVerbComesFirst", () => {
  const dock = dockOf(
    "session",
    card({ actions: [{ id: "ship" }, { id: "run" }], owner: "HUMAN" }),
    { held: true },
    {},
  );

  assert.equal(dock.canRun, true);
});

test("theDockWaitsOpen whenTheSessionIsStillReading", () => {
  const dock = dockOf("session", card({ owner: "HUMAN" }), null, {});

  assert.equal(dock.off, false);
});

test("theSessionOffersRefreshAlone whenTheTaskOffersOtherVerbsToo", () => {
  const verbs = sessionVerbs(
    /** @type {never} */ ({ actions: [{ id: "run" }, { id: "refresh" }] }),
  );

  assert.deepEqual(verbs, [{ id: "refresh" }]);
});

test("theSessionOffersNoVerb whenTheTaskCarriesNoActions", () => {
  assert.deepEqual(sessionVerbs(/** @type {never} */ ({})), []);
});

test("theCodeTabOffersTheEditor whenTheTaskOffersCodeAmongOtherVerbs", () => {
  const verb = editorVerb(
    /** @type {never} */ ({ actions: [{ id: "run" }, { id: "code" }] }),
  );

  assert.deepEqual(verb, { id: "code" });
});

test("theCodeTabOffersNoEditor whenTheTaskOffersNoCodeVerb", () => {
  const verb = editorVerb(/** @type {never} */ ({ actions: [{ id: "run" }] }));

  assert.equal(typeof verb, "undefined");
});

test("theCodeTabOffersNoEditor whenTheTaskCarriesNoActions", () => {
  const verb = editorVerb(/** @type {never} */ ({}));

  assert.equal(typeof verb, "undefined");
});
