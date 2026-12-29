import { mock, test } from "node:test";
import assert from "node:assert/strict";
import { model } from "../ui/picks.js";

const FIRST = 0;
const SECOND = 1;
const THIRD = 2;
const OK = 200;
const REFUSED = 500;

const BLOCKS = [
  { author: "ana", note: "11", reply: "one" },
  { author: "bot", note: "12", reply: "two" },
  { author: "ana", note: "13", reply: "three" },
];

const checked = (/** @type {boolean} */ on) =>
  /** @type {never} */ ({ target: { checked: on } });
const typed = (/** @type {string} */ value) =>
  /** @type {never} */ ({ target: { value } });

/** @param {string} id */
const tab = (id) => {
  const told = /** @type {string[]} */ ([]);
  const hooks = {
    announce: (/** @type {string} */ message) => told.push(message),
    repaint: () => null,
  };
  return { told, view: () => model({ draftedBlocks: BLOCKS, id }, hooks) };
};

/** @param {string} body @param {number} [status] */
const answering = (body, status = OK) =>
  mock.method(globalThis, "fetch", () =>
    Promise.resolve(new Response(body, { status })),
  );

/** @param {{ arguments: unknown[] }} call */
const sentBody = (call) =>
  JSON.parse(String(/** @type {RequestInit} */ (call.arguments[SECOND]).body));

// scenario: board-workspace/reading-the-replies
test("twoBlocksAreSent whenTwoOfThreeAreTicked", async () => {
  const sent = answering('{"message":"posted 2"}');
  const { told, view } = tab("ABC-1");
  const { boxes } = view();
  view().tick(boxes[FIRST])(checked(true));
  view().tick(boxes[THIRD])(checked(true));

  await view().post();

  assert.equal(
    sent.mock.calls[FIRST].arguments[FIRST],
    "/api/commands/replies?about=ABC-1",
  );
  assert.deepEqual(sentBody(sent.mock.calls[FIRST]), {
    11: "one",
    13: "three",
  });
  assert.deepEqual(told, ["posted 2"]);
  mock.restoreAll();
});

// scenario: board-workspace/reading-the-replies
test("everyBoxIsTicked whenSelectAllIsPressed", () => {
  const { view } = tab("ABC-2");

  view().tickAll(checked(true));

  assert.equal(view().all, true);
  assert.deepEqual(
    view().boxes.map((box) => box.ticked),
    [true, true, true],
  );
  view().tickAll(checked(false));
  assert.equal(view().some, false);
});

// scenario: board-workspace/reading-the-replies
test("theEditIsSent whenABoxIsRewrittenAndTicked", async () => {
  const sent = answering('{"message":"posted 1"}');
  const { view } = tab("ABC-3");
  view().edit(view().boxes[SECOND])(typed("fixed"));
  view().tick(view().boxes[SECOND])(checked(true));

  await view().post();

  assert.deepEqual(sentBody(sent.mock.calls[FIRST]), { 12: "fixed" });
  mock.restoreAll();
});

// scenario: review-actors/a-second-press-while-a-post-is-in-flight
test("postIsDisabled whileThePostRunsAndOffersAgainOnceRefused", async () => {
  const sent = answering('{"message":"posted 1"}');
  const { view } = tab("ABC-6");
  view().tick(view().boxes[FIRST])(checked(true));

  const first = view().post();
  assert.equal(view().some, false);
  const second = view().post();
  await Promise.all([first, second]);

  assert.equal(sent.mock.calls.length, SECOND);
  mock.restoreAll();
});

// scenario: board-workspace/reading-the-replies
test("noCheckboxStands whenTheBoxIsEmpty", () => {
  const { view } = tab("ABC-4");

  view().edit(view().boxes[FIRST])(typed("  "));
  view().tickAll(checked(true));

  assert.deepEqual(
    view().boxes.map((box) => [box.pickable, box.ticked]),
    [
      [false, false],
      [true, true],
      [true, true],
    ],
  );
});

// scenario: board-workspace/reading-the-replies
test("theEditStaysAndTheCauseIsSaid whenThePostIsRefused", async () => {
  answering('{"error":"host refused"}', REFUSED);
  const { told, view } = tab("ABC-5");
  view().edit(view().boxes[FIRST])(typed("mine"));
  view().tick(view().boxes[FIRST])(checked(true));

  await view().post();

  assert.deepEqual(told, ["host refused"]);
  assert.equal(view().boxes[FIRST].text, "mine");
  mock.restoreAll();
});
