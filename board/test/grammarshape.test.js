import { mock, test } from "node:test";
import assert from "node:assert/strict";

mock.method(globalThis, "fetch", () =>
  Promise.resolve(new Response("", { status: 404 })),
);
const store = await import("../core/store.js");
const { parse } = await import("../core/grammar.js");

const VERBS = [
  { id: "ship", takesTask: true },
  { id: "go", takesTask: false },
  { id: "open", takesProject: true, takesTask: true },
];
const TASKS = [{ alias: "login", id: "ABC-42" }];
const [SHIP, GO, OPEN] = VERBS;
const [LOGIN] = TASKS;

test("onlyVerbAndArgumentAreReturned whenTheVerbTakesNoTask", () => {
  store.set(JSON.parse(JSON.stringify({ tasks: TASKS, verbs: VERBS })));

  assert.deepEqual(parse("go login"), {
    argument: "login",
    verb: GO,
  });
});

test("noProjectIsSplit whenTheWholeArgumentNamesATask", () => {
  store.set(JSON.parse(JSON.stringify({ tasks: TASKS, verbs: VERBS })));

  assert.deepEqual(parse("open login"), {
    argument: "login",
    task: LOGIN,
    verb: OPEN,
  });
});

test("noProjectIsSplit whenTheVerbTakesNoProject", () => {
  store.set(JSON.parse(JSON.stringify({ tasks: TASKS, verbs: VERBS })));

  const parsed = parse("ship nothing");

  assert.deepEqual(
    { argument: parsed?.argument, verb: parsed?.verb },
    { argument: "nothing", verb: SHIP },
  );
  assert.equal(typeof parsed?.task, "undefined");
});
