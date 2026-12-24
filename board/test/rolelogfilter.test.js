import {
  close,
  filter,
  filterBy,
  follow,
  lines,
  onChange,
  shown,
  toggle,
} from "../ui/rolelog.js";
import { mock, test } from "node:test";
import assert from "node:assert/strict";

const serve = (/** @type {object} */ body) =>
  mock.method(globalThis, "fetch", () =>
    Promise.resolve(new Response(JSON.stringify(body))),
  );

const typed = (/** @type {string} */ value) => ({ target: { value } });

const readThree = async () => {
  const fetched = serve({ lines: [], next: 3 });
  fetched.mock.mockImplementationOnce(() =>
    Promise.resolve(
      new Response(
        JSON.stringify({
          lines: [
            '10:02 INFO acceptance ended task="ABC-42" alias="p3" verdict="passed"',
            '10:04 INFO acceptance ended task="ABC-43" alias="p4" verdict="asks"',
            '10:05 WARN acceptance check failed task="ABC-44" alias="p5"',
          ],
          next: 3,
        }),
      ),
    ),
  );
  onChange(mock.fn());
  toggle("acceptance");
  await follow("acceptance");
};

test("onlyTheEntriesHoldingTheText stand whenAFilterIsTyped", async () => {
  // scenario: board-judgement/the-filter-keeps-the-entries-holding-its-text
  await readThree();

  filterBy(typed("p4"));

  assert.deepEqual(shown(), [
    '10:04 INFO acceptance ended task="ABC-43" alias="p4" verdict="asks"',
  ]);
  mock.restoreAll();
  close();
});

test("everyFieldIsMatched whateverTheCaseOfTheText", async () => {
  await readThree();

  filterBy(typed(' VERDICT="PASSED" '));

  assert.deepEqual(shown(), [
    '10:02 INFO acceptance ended task="ABC-42" alias="p3" verdict="passed"',
  ]);
  mock.restoreAll();
  close();
});

test("everyEntryStands whenTheFilterIsBlank", async () => {
  await readThree();

  filterBy(typed("  "));

  assert.deepEqual(shown(), lines());
  assert.ok(lines().length);
  mock.restoreAll();
  close();
});

test("noEntryStands whenNoneHoldsTheText", async () => {
  await readThree();

  filterBy(typed("ABC-99"));

  assert.deepEqual(shown(), []);
  mock.restoreAll();
  close();
});

test("theFilterIsBlank whenAnotherRoleOpens", async () => {
  // scenario: board-judgement/the-filter-keeps-the-entries-holding-its-text
  await readThree();
  filterBy(typed("p4"));
  serve({ lines: [], next: 0 });

  toggle("master");

  assert.equal(filter(), "");
  mock.restoreAll();
  close();
});
