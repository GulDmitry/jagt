import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

serveFiles({
  "i18n/en.json": {
    "grammar.needs-task": "{verb} needs a task",
    "grammar.no-task": "no task {argument}",
    "grammar.ok": "ok {hint}",
    "grammar.plain": "plain {word}",
  },
});
const store = await import("../core/store.js");
const { parse, verdictOf } = await import("../core/grammar.js");

/** @param {unknown} value */
const copy = (value) => JSON.parse(JSON.stringify(value));

const VERBS = [
  { hint: "ships", id: "ship", takesTask: true },
  { aliases: ["start"], hint: "goes", id: "go", takesTask: false },
  { hint: "opens", id: "open", takesProject: true, takesTask: true },
];
const TASKS = [{ alias: "login", id: "ABC-42" }];

/** @param {unknown} verbs */
const load = (verbs = VERBS) => store.set(copy({ tasks: TASKS, verbs }));

test("nothingIsParsed whenTheLineIsBlank", () => {
  load();

  assert.equal(parse("   "), null);
});

test("nothingIsParsed whenTheFirstWordIsNoVerb", () => {
  load();

  assert.equal(parse("hello there"), null);
});

test("theVerbIsFoundByAlias whenTheAliasIsTyped", () => {
  load();

  assert.equal(parse("START")?.verb.id, "go");
});

test("anIdBeatsAnAlias whenAnotherVerbCarriesItAsAlias", () => {
  load([
    { aliases: ["b"], hint: "", id: "a" },
    { hint: "", id: "b" },
  ]);

  assert.equal(parse("b")?.verb.id, "b");
});

test("theTaskIsResolved whenTheVerbTakesOne", () => {
  load();

  assert.equal(parse("ship login")?.task?.id, "ABC-42");
});

test("theRestIsTheProject whenTheTaskIsTheFirstWordOnly", () => {
  load();

  const parsed = parse("open ABC-42 my project");

  assert.deepEqual(
    [parsed?.task?.id, parsed?.project],
    ["ABC-42", "my project"],
  );
});

test("noTaskIsResolved whenTheVerbTakesOneAndNothingMatches", () => {
  load();

  assert.equal(typeof parse("ship nothing")?.task, "undefined");
});

test("theArgumentIsKept whenTheVerbTakesNoTask", () => {
  load();

  assert.equal(parse("go fast now")?.argument, "fast now");
});

test("noVerdictIsGiven whenTheLineIsEmpty", () => {
  load();

  assert.deepEqual(verdictOf(""), { text: "" });
});

test("aPlainWordsNoticeIsGiven whenTheLineIsNoCommand", () => {
  load();

  assert.deepEqual(verdictOf("hello there"), { text: "plain hello" });
});

test("theLineIsOk whenTheVerbTakesNoTask", () => {
  load();

  assert.deepEqual(verdictOf("go"), { kind: "ok", text: "ok goes" });
});

test("theLineIsBad whenTheTaskIsUnknown", () => {
  load();

  assert.deepEqual(verdictOf("ship nothing"), {
    kind: "bad",
    text: "no task nothing",
  });
});

test("theLineIsBad whenTheTaskIsMissing", () => {
  load();

  assert.deepEqual(verdictOf("ship"), {
    kind: "bad",
    text: "ship needs a task",
  });
});

test("theLineIsOk whenTheTaskIsKnown", () => {
  load();

  assert.deepEqual(verdictOf("ship login"), { kind: "ok", text: "ok ships" });
});
