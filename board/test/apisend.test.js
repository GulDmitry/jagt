import { mock, test } from "node:test";
import assert from "node:assert/strict";
import { sayTo } from "../core/api.js";

test("theBodyIsSentAsJson whenALineIsSaid", async () => {
  const fetched = mock.method(globalThis, "fetch", () =>
    Promise.resolve(new Response("{}")),
  );

  await sayTo("a", "go");

  const [
    {
      arguments: [, init],
    },
  ] = fetched.mock.calls;
  assert.deepEqual(init?.headers, {
    "Content-Type": "application/json",
  });
  mock.restoreAll();
});
