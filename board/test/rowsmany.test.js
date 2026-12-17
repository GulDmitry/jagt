import assert from "node:assert/strict";
import { manyProjects } from "../components/rows.js";
import { test } from "node:test";

test("projectsAreNotMany whenATaskHasNoRepoBesideOne", () => {
  const tasks = [{ repos: [{ project: "a" }] }, {}];

  assert.equal(manyProjects(/** @type {never} */ (tasks)), false);
});

test("projectsAreMany whenTheReposSpanTwoProjects", () => {
  const tasks = [
    { repos: [{ project: "a" }] },
    { repos: [{ project: "b" }] },
    {},
  ];

  assert.equal(manyProjects(/** @type {never} */ (tasks)), true);
});

test("projectsAreNotMany whenOneProjectRepeats", () => {
  const tasks = [{ repos: [{ project: "a" }] }, { repos: [{ project: "a" }] }];

  assert.equal(manyProjects(/** @type {never} */ (tasks)), false);
});

test("projectsAreNotMany whenARepoHasNoProjectBesideOne", () => {
  const tasks = [{ repos: [{ project: "a" }] }, { repos: [{ project: null }] }];

  assert.equal(manyProjects(/** @type {never} */ (tasks)), false);
});
