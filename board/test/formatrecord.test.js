import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

const FILES = { "i18n/en.json": { "stop.at": "stopped {at}" } };
serveFiles(FILES);
const { originLabel, stopLines, switchLines } =
  await import("../core/format.js");

test("switchesReadNameAndSaying whenTheTaskHasSwitches", () => {
  assert.deepEqual(switchLines({ switches: { deploy: "on", review: "off" } }), [
    "deploy: on",
    "review: off",
  ]);
});

test("noSwitchLinesExist whenTheTaskHasNoSwitches", () => {
  assert.deepEqual(switchLines({}), []);
});

test("stopLinesKeepOnlyWhatWasSaid whenTheStopHasNoTriage", () => {
  assert.deepEqual(
    stopLines({
      stop: {
        at: Date.parse("2026-11-17T09:05:00Z"),
        evidence: "ci red",
        next: "fix it",
      },
    }),
    ["ci red", "fix it", "stopped 17 Nov 2026, 09:05 UTC"],
  );
});

test("noStopLinesExist whenTheTaskIsNotStopped", () => {
  assert.deepEqual(stopLines({}), []);
});

test("historyLabelNamesTheCheckerRole whenAnAcceptanceStepCarriesOne", () => {
  assert.equal(
    originLabel({ origin: "ACCEPTANCE", role: "security" }),
    "security",
  );
});

test("historyLabelKeepsAcceptance whenTheStepCarriesNoRole", () => {
  assert.equal(originLabel({ origin: "ACCEPTANCE" }), "acceptance");
});

test("historyLabelKeepsTheOrigin whenAnotherOriginCarriesARole", () => {
  assert.equal(
    originLabel({ origin: "AUTO_REVIEW", role: "security" }),
    "auto-review",
  );
});

test("onlyAHeaderIsMuted whenALineMerelyContainsDiffWords", async () => {
  const { diffLineClass } = await import("../core/format.js");

  assert.deepEqual(
    ["x diff here", "  index of", "a @@ b", "--- a/f", "@@ -1 +1 @@"].map(
      diffLineClass,
    ),
    ["", "", "", "muted", "muted"],
  );
});
