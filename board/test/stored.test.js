import { load, save } from "../core/stored.js";
import assert from "node:assert/strict";
import { test } from "node:test";

/** @param {object} storage */
const useStorage = (storage) =>
  Object.defineProperty(globalThis, "localStorage", {
    configurable: true,
    value: storage,
  });

test("loadsTheSavedValue whenStorageHoldsJson", () => {
  useStorage({ getItem: () => '{"p1":3}' });

  assert.deepEqual(load("jagt.key", {}), { p1: 3 });
});

test("loadsTheFallback whenNothingWasSaved", () => {
  useStorage({ getItem: () => null });

  assert.deepEqual(load("jagt.key", ["none"]), ["none"]);
});

test("loadsTheFallback whenTheSavedTextIsNotJson", () => {
  useStorage({ getItem: () => "{broken" });

  assert.deepEqual(load("jagt.key", {}), {});
});

test("loadsTheFallback whenStorageIsBlocked", () => {
  useStorage({
    getItem: () => {
      throw new Error("blocked");
    },
  });

  assert.deepEqual(load("jagt.key", ["none"]), ["none"]);
});

test("savesTheValueAsJsonUnderItsKey whenStorageWorks", () => {
  /** @type {string[]} */
  const written = [];
  useStorage({
    setItem: (/** @type {string} */ key, /** @type {string} */ value) =>
      written.push(key, value),
  });

  save("jagt.key", { p1: 3 });

  assert.deepEqual(written, ["jagt.key", '{"p1":3}']);
});

test("savesNothingAndThrowsNothing whenStorageIsBlocked", () => {
  useStorage({
    setItem: () => {
      throw new Error("blocked");
    },
  });

  assert.doesNotThrow(() => save("jagt.key", {}));
});
