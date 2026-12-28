import assert from "node:assert/strict";
import { said } from "../ui/keyhint.js";
import { test } from "node:test";

test("hintListsOnlyTheFixedKeys whenTheRowHasNoVerb", () => {
  const absent = [].pop();

  assert.equal(
    said(absent),
    "keys.walk · keys.open · keys.next · keys.tabs · keys.new · keys.filter · keys.command",
  );
});

test("hintNamesTheRowVerbKey whenTheRowOffersOne", () => {
  const verb = /** @type {never} */ ({ key: "d", label: "Deploy" });

  assert.equal(
    said(verb),
    "keys.walk · keys.open · keys.next · d deploy · keys.tabs · keys.new · keys.filter · keys.command",
  );
});

test("hintSkipsTheRowVerb whenItHasNoKey", () => {
  const verb = /** @type {never} */ ({ label: "Deploy" });

  assert.equal(
    said(verb),
    "keys.walk · keys.open · keys.next · keys.tabs · keys.new · keys.filter · keys.command",
  );
});
