import { files, original } from "../viewer/patch.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const MODIFIED = [
  "diff --git a/src/a.txt b/src/a.txt",
  "index 111..222 100644",
  "--- a/src/a.txt",
  "+++ b/src/a.txt",
  "@@ -1,3 +1,3 @@",
  " one",
  "-two",
  "+TWO",
  " three",
].join("\n");

test("noFiles whenTheDiffIsEmpty", () => {
  assert.deepEqual(files(""), []);
});

test("linesBeforeTheFirstHeaderAreIgnored whenTheDiffHasAPreamble", () => {
  assert.deepEqual({ count: files(`noise\n${MODIFIED}`).length }, { count: 1 });
});

test("pathIsTheTargetPath whenAFileIsModified", () => {
  const [{ path }] = files(MODIFIED);

  assert.equal(path, "src/a.txt");
});

test("addedAndRemovedAreCounted whenAHunkChangesLines", () => {
  const [one] = files(MODIFIED);

  assert.deepEqual(
    { added: one.added, removed: one.removed },
    { added: 1, removed: 1 },
  );
});

test("hunkKeepsItsStartCountAndLines whenAHunkIsRead", () => {
  const [one] = files(MODIFIED);

  assert.deepEqual(one.hunks, [
    { count: 3, lines: [" one", "-two", "+TWO", " three"], start: 1 },
  ]);
});

test("hunkCountIsOne whenTheHeaderOmitsIt", () => {
  const diff = "diff --git a/f b/f\n--- a/f\n+++ b/f\n@@ -2 +2 @@\n-x\n+y";

  const [
    {
      hunks: [{ count }],
    },
  ] = files(diff);

  assert.deepEqual({ count }, { count: 1 });
});

test("fileIsGone whenTheTargetIsDevNull", () => {
  const diff = "diff --git a/f b/f\n--- a/f\n+++ /dev/null\n@@ -1 +0,0 @@\n-x";

  const [one] = files(diff);

  assert.deepEqual(
    { gone: one.gone, path: one.path, removed: one.removed },
    { gone: true, path: "f", removed: 1 },
  );
});

test("everyFileIsListed whenTheDiffNamesTwo", () => {
  const diff = `${MODIFIED}\ndiff --git a/b b/b\n--- /dev/null\n+++ b/b\n@@ -0,0 +1 @@\n+new`;

  assert.deepEqual(
    files(diff).map((one) => ({ added: one.added, path: one.path })),
    [
      { added: 1, path: "src/a.txt" },
      { added: 1, path: "b" },
    ],
  );
});

test("plusPlusPlusLineInsideAHunkIsContent whenItStartsWithPlusPlusPlusSpace", () => {
  const diff = "diff --git a/f b/f\n--- a/f\n+++ b/f\n@@ -0,0 +1 @@\n+++ text";

  const [{ added }] = files(diff);

  assert.deepEqual({ added }, { added: 1 });
});

test("textBeforeIsRebuilt whenAHunkReplacesALine", () => {
  const [one] = files(MODIFIED);

  assert.equal(original("one\nTWO\nthree", one.hunks), "one\ntwo\nthree");
});

test("textBeforeKeepsLinesBetweenHunks whenTwoHunksChange", () => {
  const hunks = [
    { count: 1, lines: ["-a", "+A"], start: 1 },
    { count: 1, lines: ["-d", "+D"], start: 4 },
  ];

  assert.equal(original("A\nb\nc\nD\ne", hunks), "a\nb\nc\nd\ne");
});

test("textBeforeLacksTheAddedLines whenAHunkOnlyAdds", () => {
  const hunks = [{ count: 1, lines: ["+x"], start: 1 }];

  assert.equal(original("x\nrest", hunks), "rest");
});

test("textBeforeHasTheDeletedLine whenAHunkOnlyDeletes", () => {
  const hunks = [{ count: 0, lines: ["-y"], start: 1 }];

  assert.equal(original("a\nb", hunks), "a\ny\nb");
});

const WITH_LITERAL_MARKERS = [
  "diff --git a/n.txt b/n.txt",
  "--- a/n.txt",
  "+++ b/n.txt",
  "@@ -10,20 +30,40 @@",
  " keep",
  "+@@ -1 +1 @@",
  "+diff --git a/x b/x",
  "\\ No newline at end of file",
].join("\n");

test("markerLookingContentIsContent whenAnAddedLineQuotesAHunkOrFileHeader", () => {
  const [one, ...others] = files(WITH_LITERAL_MARKERS);

  assert.deepEqual(others, []);
  assert.deepEqual({ added: one.added }, { added: 2 });
  assert.deepEqual(
    one.hunks.map(({ start, count, lines }) => ({
      count,
      lines: lines.length,
      start,
    })),
    [{ count: 40, lines: 3, start: 30 }],
  );
});

test("aFileIsNotGone whenItsPatchHasNoTargetLine", () => {
  const [one] = files("diff --git a/img.png b/img.png\nBinary files differ");

  assert.deepEqual(one, {
    added: 0,
    gone: false,
    hunks: [],
    path: "img.png",
    removed: 0,
  });
});

test("theTargetLineNamesThePath whenTheDiffLineHoldsASpaceBeforeASlash", () => {
  const [one] = files(
    "diff --git a/dir b/x.txt b/dir b/x.txt\n--- a/dir b/x.txt\n+++ b/dir b/x.txt",
  );

  assert.equal(one.path, "dir b/x.txt");
  assert.equal(one.gone, false);
});

test("textBeforeTheFirstFileIsIgnored whenAPreambleLooksLikeATarget", () => {
  assert.deepEqual(files("+++ b/preamble.txt\n"), []);
});
