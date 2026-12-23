import assert from "node:assert/strict";
import { show } from "../ui/badge.js";
import { test } from "node:test";

const NONE = 0;
const TWO = 2;

/** @param {{ stale?: boolean, badging?: "works" | "refuses" | "absent", canClear?: boolean }} options */
const browser = ({ stale = false, badging = "works", canClear = true }) => {
  /** @type {unknown[]} */
  const calls = [];
  const apis = {
    absent: {},
    refuses: { setAppBadge: () => Promise.reject(new Error("not installed")) },
    works: {
      clearAppBadge: () => Promise.resolve(calls.push("clear")),
      setAppBadge: (/** @type {number} */ count) =>
        Promise.resolve(calls.push(count)),
    },
  };
  /** @type {Record<string, unknown>} */
  const navigatorStub = { ...apis[badging] };
  if (!canClear) {
    delete navigatorStub.clearAppBadge;
  }
  Object.defineProperty(globalThis, "navigator", {
    configurable: true,
    value: navigatorStub,
  });
  Object.defineProperty(globalThis, "document", {
    configurable: true,
    value: {
      body: {
        classList: {
          contains: (/** @type {string} */ name) => stale && name === "stale",
        },
      },
    },
  });
  return calls;
};

// scenario: board/the-backend-goes-away
test("iconShowsWaitingCount whenBackendIsReachable", () => {
  const calls = browser({});

  show(TWO);

  assert.deepEqual(calls, [TWO]);
});

test("iconShowsNoBadge whenNoTaskWaits", () => {
  const calls = browser({});

  show(NONE);

  assert.deepEqual(calls, ["clear"]);
});

test("iconShowsNoBadge whenBackendIsUnreachable", () => {
  const calls = browser({ stale: true });

  show(TWO);

  assert.deepEqual(calls, ["clear"]);
});

test("nothingThrows whenBrowserLacksBadgingApi", () => {
  browser({ badging: "absent" });

  assert.doesNotThrow(() => show(TWO));
});

test("nothingThrows whenBrowserCannotClearBadge", () => {
  browser({ canClear: false });

  assert.doesNotThrow(() => show(NONE));
});

test("nothingThrows whenBrowserRefusesBadge", async () => {
  browser({ badging: "refuses" });

  show(TWO);

  await new Promise((resolve) => {
    setTimeout(resolve);
  });
});
