import { afterEach, mock, test } from "node:test";
import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";

const loads = { count: 0 };
/** @returns {Promise<typeof import("../core/i18n.js")>} */
const fresh = () => {
  loads.count += 1;
  return import(`../core/i18n.js?mod=${loads.count}`);
};

afterEach(() => mock.restoreAll());

test("theModifierIsCtrl whenTheBrowserIsNotApple", async () => {
  serveFiles({ "i18n/en.json": { chord: "{mod}K" } });
  const { t: translate } = await fresh();

  assert.equal(translate("chord"), "Ctrl+K");
});

test("theModifierIsCommand whenTheBrowserIsApple", async () => {
  serveFiles({ "i18n/en.json": { chord: "{mod}K" } });
  Object.defineProperty(globalThis, "navigator", {
    configurable: true,
    value: { userAgent: "Mac" },
  });
  const { t: translate } = await fresh();
  Reflect.deleteProperty(globalThis, "navigator");

  assert.equal(translate("chord"), "⌘K");
});
