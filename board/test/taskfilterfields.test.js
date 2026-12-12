import assert from "node:assert/strict";
import { byText } from "../ui/taskfilter.js";
import { test } from "node:test";

test("aMissingAliasMatchesNothing whenTheNeedleIsText", () => {
  const tasks = /** @type {never[]} */ ([{ id: "ABC-43", title: "Docs" }]);

  assert.deepEqual(byText(tasks, "here"), []);
});
