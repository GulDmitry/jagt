import { close, follow, lines, onChange, open, toggle } from "../ui/rolelog.js";
import { mock, test } from "node:test";
import assert from "node:assert/strict";

const serve = (/** @type {object} */ body) =>
  mock.method(globalThis, "fetch", () =>
    Promise.resolve(new Response(JSON.stringify(body))),
  );

test("theLogOpensAndReads whenARoleIsToggled", async () => {
  const secondCall = 1;
  const fetched = serve({ lines: ["one"], next: 1 });
  fetched.mock.mockImplementationOnce(
    () =>
      Promise.resolve(
        new Response(JSON.stringify({ lines: ["two"], next: 2 })),
      ),
    secondCall,
  );
  onChange(mock.fn());

  toggle("master");
  await follow("master");

  assert.equal(open(), "master");
  assert.deepEqual(lines(), ["one", "two"]);
  mock.restoreAll();
  close();
});

test("theLogCloses whenTheOpenRoleIsToggledAgain", () => {
  serve({ lines: [], next: 0 });
  onChange(mock.fn());
  toggle("master");

  toggle("master");

  assert.equal(open(), null);
  mock.restoreAll();
});

test("nothingIsRead whenTheRoleIsNotTheOpenOne", async () => {
  const fetched = serve({ lines: ["x"], next: 1 });
  close();

  await follow("master");

  assert.deepEqual(fetched.mock.calls, []);
  mock.restoreAll();
});

test("theLogKeepsItsLines whenTheReadFails", async () => {
  mock.method(globalThis, "fetch", () => Promise.reject(new Error("down")));
  onChange(mock.fn());
  toggle("master");

  await follow("master");

  assert.deepEqual(lines(), []);
  mock.restoreAll();
  close();
});
