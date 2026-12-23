import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

const FILES = {
  "i18n/en.json": {
    "header.clear": "clear {n}",
    "header.filtered": "{on} filters hide {held}",
    "header.order.added": "by added",
    "header.order.added.tip": "to added",
    "header.order.alias": "by alias",
    "header.order.alias.tip": "to alias",
    "header.phase.off": "hide {label}",
    "header.phase.on": "show {label}",
    "header.phase.status": "counts: {status}",
  },
};
serveFiles(FILES);
const { clearLabel, emptyFacts, orderFacts, segments } =
  await import("../ui/phasefacts.js");

test("theEmptyTextShows whenNothingIsHeld", () => {
  const held = 0;
  const showing = 0;
  const on = 0;
  const facts = emptyFacts(held, showing, on, false);

  assert.deepEqual([facts.emptyHidden, facts.filteredHidden], [false, true]);
});

test("theEmptyTextHides whileARoleLogStandsOnAnEmptyBoard", () => {
  const held = 0;
  const showing = 0;
  const on = 0;
  const facts = emptyFacts(held, showing, on, true);

  assert.equal(facts.emptyHidden, true);
});

test("theFilteredTextShows whenEverythingIsFilteredOut", () => {
  const held = 3;
  const showing = 0;
  const on = 1;
  const facts = emptyFacts(held, showing, on, false);

  assert.deepEqual(
    [facts.emptyHidden, facts.filteredHidden, facts.filtered],
    [true, false, "1 filters hide 3"],
  );
});

test("neitherTextShows whenSomethingIsShown", () => {
  const held = 3;
  const showing = 2;
  const on = 1;
  const facts = emptyFacts(held, showing, on, false);

  assert.deepEqual([facts.emptyHidden, facts.filteredHidden], [true, true]);
});

test("aPhaseCountsItsTasksAndTipsItsToggle whenHeldOrNot", () => {
  const phases = [
    { id: "WORK", label: "Work" },
    { id: "DONE", label: "Done" },
  ];
  const tasks = [
    { phase: "WORK", statusLabel: "working" },
    { phase: "WORK", statusLabel: "working" },
  ];

  const built = segments(
    phases,
    /** @type {never} */ (tasks),
    (phase) => phase === "WORK",
  );

  assert.deepEqual(
    built.map((one) => ({
      className: one.className,
      held: one.held,
      pressed: one.pressed,
      tip: one.tip,
    })),
    [
      {
        className: "phase",
        held: 2,
        pressed: true,
        tip: "hide Work\ncounts: working",
      },
      { className: "phase empty", held: 0, pressed: false, tip: "show Done" },
    ],
  );
});

test("aPhaseTipListsEachStatusOnce whenRowsShareAStatusOrArePaused", () => {
  const phases = [{ id: "DEPLOY", label: "Deploy" }];
  const tasks = [
    { phase: "DEPLOY", statusLabel: "deployed" },
    { phase: "DEPLOY", statusLabel: "deploy conflict" },
    { phase: "DEPLOY", statusLabel: "paused" },
    { phase: "DEPLOY", statusLabel: "deployed" },
    { phase: "BUILD", statusLabel: "working" },
  ];

  const [deploy] = segments(phases, /** @type {never} */ (tasks), () => false);

  assert.equal(
    deploy.tip,
    "show Deploy\ncounts: deployed\ncounts: deploy conflict\ncounts: paused",
  );
});

test("theOrderNamesTheCurrentAndTipsTheOther whenSortedByAlias", () => {
  assert.deepEqual(orderFacts(true), {
    label: "by alias",
    tip: "to added",
  });
});

test("theOrderNamesTheCurrentAndTipsTheOther whenSortedByAdded", () => {
  assert.deepEqual(orderFacts(false), {
    label: "by added",
    tip: "to alias",
  });
});

test("theClearButtonSaysTheCount whenFiltersAreOn", () => {
  const on = 2;

  assert.equal(clearLabel(on), "clear 2");
});
