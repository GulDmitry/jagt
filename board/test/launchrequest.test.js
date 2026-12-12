import { mock, test } from "node:test";
import { problem, send } from "../ui/launchrequest.js";
import assert from "node:assert/strict";

test("problemNamesWords whenTheTicketHasASpace", () => {
  const found = problem({
    chosen: "app",
    notes: "",
    planned: false,
    projectCount: 2,
    ticket: "fix it",
  });

  assert.equal(found, "launch.problem.words");
});

test("problemNamesEmpty whenNeitherTicketNorNotesAreGiven", () => {
  const found = problem({
    chosen: "app",
    notes: "  ",
    planned: false,
    projectCount: 2,
    ticket: " ",
  });

  assert.equal(found, "launch.problem.empty");
});

test("problemAsksForAProject whenOnlyNotesAreGivenAmongSeveralProjects", () => {
  const found = problem({
    chosen: "",
    notes: "do it",
    planned: false,
    projectCount: 2,
    ticket: "",
  });

  assert.equal(found, "launch.problem.notes");
});

test("noProblem whenOnlyNotesAreGivenAndOneProjectExists", () => {
  const found = problem({
    chosen: "",
    notes: "do it",
    planned: true,
    projectCount: 1,
    ticket: "",
  });

  assert.equal(found, null);
});

test("problemAsksForAProject whenATicketHasNoProjectAndNoPlan", () => {
  const found = problem({
    chosen: "",
    notes: "",
    planned: false,
    projectCount: 1,
    ticket: "ABC-42",
  });

  assert.equal(found, "launch.problem.project");
});

test("noProblem whenATicketHasAChosenProject", () => {
  const found = problem({
    chosen: "app",
    notes: "",
    planned: false,
    projectCount: 2,
    ticket: "ABC-42",
  });

  assert.equal(found, null);
});

test("sendPostsPlanMode whenThePlanIsTicked", async () => {
  const fetched = mock.method(globalThis, "fetch", () =>
    Promise.resolve(new Response("{}")),
  );

  await send({
    baseBranch: "release",
    notes: "n",
    planned: true,
    project: "app",
    ref: "ABC-42",
    strategy: "fresh",
  });

  const [
    {
      arguments: [url, init],
    },
  ] = fetched.mock.calls;
  assert.equal(url, "/api/tasks");
  assert.deepEqual(JSON.parse(String(init?.body)), {
    baseBranch: "release",
    mode: "plan",
    notes: "n",
    project: "app",
    ref: "ABC-42",
    strategy: "fresh",
  });
  mock.restoreAll();
});

test("sendPostsNoMode whenThePlanIsNotTicked", async () => {
  const fetched = mock.method(globalThis, "fetch", () =>
    Promise.resolve(new Response("{}")),
  );

  await send({
    baseBranch: "release",
    notes: "",
    planned: false,
    project: "app",
    ref: "ABC-42",
    strategy: "fresh",
  });

  const [
    {
      arguments: [, init],
    },
  ] = fetched.mock.calls;
  assert.equal(JSON.parse(String(init?.body)).mode, null);
  mock.restoreAll();
});
