import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

serveFiles({ "i18n/en.json": {} });
const { actionRows, overflowRows, overflowTip } =
  await import("../components/cardfacts.js");

/** @param {object} fields */
const task = (fields) => /** @type {never} */ (fields);

test("theHighlightedMoveLeadsItsRow whenItIsNotFirstOnTheWire", () => {
  const rows = actionRows(
    task({
      actions: [
        { group: "flow", id: "pause" },
        { group: "flow", id: "deploy", primary: true },
        { apart: true, group: "flow", id: "done" },
      ],
    }),
  );

  assert.deepEqual(
    rows.flatMap((row) => row.items.map((item) => item.action.id)),
    ["deploy", "pause", "done"],
  );
});

test("aRareVerbLeavesTheRows whenItIsNotTheHighlightedMove", () => {
  const actions = [
    { group: "flow", id: "deploy", primary: true },
    { group: "flow", id: "revert", rare: true },
    { group: "tool", id: "focus" },
    { group: "tool", id: "respawn", rare: true },
  ];

  assert.deepEqual(
    actionRows(task({ actions })).flatMap((row) =>
      row.items.map((item) => item.action.id),
    ),
    ["deploy", "focus"],
  );
  assert.deepEqual(
    overflowRows(task({ actions })).map((row) => [
      row.group,
      row.items.map((item) => item.action.id),
    ]),
    [
      ["flow", ["revert"]],
      ["tool", ["respawn"]],
    ],
  );
});

// scenario: board-verbs/revert-is-the-highlighted-move
test("aRareVerbStaysOnTheCard whenItIsTheHighlightedMove", () => {
  const actions = [
    { group: "flow", id: "revert", primary: true, rare: true },
    { group: "tool", id: "respawn", rare: true },
  ];

  assert.deepEqual(
    actionRows(task({ actions })).flatMap((row) =>
      row.items.map((item) => item.action.id),
    ),
    ["revert"],
  );
  assert.deepEqual(
    overflowRows(task({ actions })).flatMap((row) =>
      row.items.map((item) => item.action.id),
    ),
    ["respawn"],
  );
});

test("theOverflowTipNamesEachVerbWithItsKey whenOneHasAKey", () => {
  const tip = overflowTip(
    task({
      actions: [
        { group: "tool", id: "respawn", label: "Restart agent", rare: true },
        { group: "flow", id: "revert", key: "v", label: "Revert", rare: true },
      ],
    }),
  );

  assert.equal(tip, "Restart agent\nRevert v");
});

test("noOverflowRows whenNoVerbIsRare", () => {
  assert.deepEqual(
    overflowRows(task({ actions: [{ group: "flow", id: "ship" }] })),
    [],
  );
});
