import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

const FILES = {
  "i18n/en.json": {
    "card.tier.tip": "runs on {model}",
    "stop.at": "stopped {at}",
  },
};
serveFiles(FILES);
const { actionRows, badgeTip, detailClass, flagTexts, titleLines, verbClass } =
  await import("../components/cardfacts.js");

/** @param {object} fields */
const task = (fields) => /** @type {never} */ (fields);

test("aVerbDrawnApartIsNeverPrimary whenItIsBoth", () => {
  assert.equal(verbClass(task({ apart: true, primary: true })), "apart");
});

test("aVerbHasNoClass whenItIsPlain", () => {
  assert.equal(typeof verbClass(task({})), "undefined");
});

test("aPrimaryDeployAgainNamesBoth whenItIsAnAgainVerb", () => {
  assert.equal(
    verbClass(task({ again: true, primary: true })),
    "primary again",
  );
});

test("aVerbWearsQuiet whenItsPressChangedNothing", () => {
  assert.equal(verbClass(task({}), true), "quiet");
});

test("verbsGroupInOrderAndApartEndsTheRow whenGroupsAlternate", () => {
  const rows = actionRows(
    task({
      actions: [
        { apart: true, group: "g1", id: "a" },
        { group: "g1", id: "b" },
        { group: "g2", id: "c" },
        { group: "session", id: "s" },
      ],
    }),
  );

  assert.deepEqual(
    rows.map((row) => [row.group, row.items.map((item) => item.action.id)]),
    [
      ["g1", ["b", "a"]],
      ["g2", ["c"]],
    ],
  );
});

test("noVerbIsDrawn whenItsGroupIsTheTabsOrTheSessions", () => {
  const rows = actionRows(
    task({
      actions: [
        { group: "tool", id: "focus" },
        { group: "tab", id: "code" },
        { group: "session", id: "run" },
      ],
    }),
  );

  assert.deepEqual(
    rows.flatMap((row) => row.items.map((item) => item.action.id)),
    ["focus"],
  );
});

test("aProblemIsBroken whateverTheTierSays", () => {
  assert.equal(
    detailClass(task({ attention: "OPTIONAL", detailKind: "PROBLEM" })),
    "detail problem",
  );
});

test("aMoveOfYoursIsColoured whenTheTierIsNotOptional", () => {
  assert.equal(
    detailClass(task({ attention: "REQUIRED", detailKind: "YOURS" })),
    "detail you",
  );
});

test("aMoveOfYoursDropsItsColour whenTheTierIsOptional", () => {
  assert.equal(
    detailClass(task({ attention: "OPTIONAL", detailKind: "YOURS" })),
    "detail",
  );
});

test("theTitleNamesTheTierAndSwitches whenBothAreSet", () => {
  const lines = titleLines(task({ switches: { alpha: "on" }, tier: "heavy" }));

  assert.deepEqual(lines, ["runs on heavy", "alpha: on"]);
});

test("theTitleCountsTheRefusedMasterReads whenSomeWereRefused", () => {
  const lines = titleLines(task({ masterRefusals: 3 }));

  assert.deepEqual(lines, ["card.master-refused.tip"]);
});

test("theTitleHasNoRefusalLine whenNoMasterReadWasRefused", () => {
  assert.deepEqual(titleLines(task({ masterRefusals: 0 })), []);
});

test("theTitleNamesTheRightsTheHumanKeepsAndTheMasterHolds whenOneIsHanded", () => {
  // scenario: board-workspace/a-card-names-the-rights-you-keep
  const lines = titleLines(task({ handed: ["replan"], kept: ["plan"] }));

  assert.deepEqual(lines, ["card.rights.kept.tip", "card.rights.handed.tip"]);
});

test("theTitleHasNoMasterHoldsLine whenNoRightIsHanded", () => {
  const lines = titleLines(task({ handed: [], kept: ["plan", "replan"] }));

  assert.deepEqual(lines, ["card.rights.kept.tip"]);
});

test("theBadgeTipListsHintAndStop whenTheTaskIsStopped", () => {
  const tip = badgeTip(
    task({ hint: "look", stop: { at: 1763370300000, evidence: "why" } }),
  );

  assert.equal(tip, "look\nwhy\nstopped 17 Nov 2025, 09:05 UTC");
});

test("theFlagIsNamedAndTipped whenItIsDrawn", () => {
  assert.deepEqual(flagTexts(), { label: "card.flag", tip: "card.flag.tip" });
});

test("theTitleHasNoLines whenThereIsNoTierNorSwitch", () => {
  assert.deepEqual(titleLines(task({})), []);
});

test("aMoveIsPlain whenItIsNeitherAProblemNorYours", () => {
  assert.equal(
    detailClass(task({ attention: "REQUIRED", detailKind: "THEIRS" })),
    "detail",
  );
});

test("noActionRows whenTheTaskHasNoActions", () => {
  assert.deepEqual(actionRows(task({})), []);
});
