import { changes, file, search, tree } from "../viewer/read.js";
import { mock, test } from "node:test";
import assert from "node:assert/strict";

const serve = (/** @type {object} */ body) =>
  mock.method(globalThis, "fetch", () =>
    Promise.resolve(new Response(JSON.stringify(body))),
  );

test("theTreeIsReadFromItsUrl whenATaskIsGiven", async () => {
  const fetched = serve([{ files: ["a.txt"], project: "alpha" }]);

  const read = await tree("ABC-42");

  const [
    {
      arguments: [url],
    },
  ] = fetched.mock.calls;
  assert.equal(url, "/api/tasks/code/tree?task=ABC-42");
  assert.deepEqual(read, [{ files: ["a.txt"], project: "alpha" }]);
  mock.restoreAll();
});

test("eachRepoCarriesItsChangedFiles whenTheDiffIsRead", async () => {
  serve([
    {
      cut: true,
      diff: "diff --git a/x.txt b/x.txt\n@@ -1 +1 @@\n-a\n+b\n",
      project: "alpha",
    },
  ]);

  const repos = await changes("ABC-42");

  const [{ cut, files, project }] = repos;
  const [{ path }] = files;
  assert.equal(project, "alpha");
  assert.equal(cut, true);
  assert.equal(path, "x.txt");
  mock.restoreAll();
});

test("thePathIsEncoded whenAFileIsRead", async () => {
  const fetched = serve({ kind: "text", path: "a b.txt", text: "" });

  await file("ABC-42", { path: "a b.txt", project: "alpha" });

  const [
    {
      arguments: [url],
    },
  ] = fetched.mock.calls;
  assert.equal(
    url,
    "/api/tasks/code/file?task=ABC-42&project=alpha&path=a%20b.txt",
  );
  mock.restoreAll();
});

test("theQueryIsEncoded whenTheCodeIsSearched", async () => {
  const fetched = serve({ hits: [] });

  await search("ABC-42", "alpha", "a&b");

  const [
    {
      arguments: [url],
    },
  ] = fetched.mock.calls;
  assert.equal(url, "/api/tasks/code/search?task=ABC-42&project=alpha&q=a%26b");
  mock.restoreAll();
});
