import { readFileSync, readdirSync } from "node:fs";
import assert from "node:assert/strict";
import { test } from "node:test";

const root = new URL("../", import.meta.url);

const LITERAL = /(?<quote>["'`])(?:\\.|(?!\k<quote>)[^])*\k<quote>/gu;
const HOST_PROPERTY = /[\w$]\.(?:platform|terminal|editor|starter)\b/u;
const HOST_KEY = /["'](?:platform|terminal|editor|starter)["']/u;

/** @param {string} source */
const readsTheHost = (source) =>
  HOST_PROPERTY.test(source.replaceAll(LITERAL, '""')) || HOST_KEY.test(source);

const sources = readdirSync(root, { encoding: "utf8", recursive: true })
  .filter((file) => /\.m?js$/u.test(file))
  .filter(
    (file) =>
      !/^(?:node_modules|vendor|test|coverage|coverage-floors)\//u.test(file),
  )
  .sort();

// scenario: platform/a-board-file-reads-the-host
test("noBoardFileReadsPlatformTerminalEditorOrStarter", () => {
  const reading = sources.filter((file) =>
    readsTheHost(readFileSync(new URL(file, root), "utf8")),
  );

  assert.deepEqual(reading, []);
});

test("aReadOfTheHostIsRecognised whenItIsAPropertyOrAKey", () => {
  const reads = [
    "if (data.terminal) { hide(); }",
    "const { editor } = cfg; cfg.editor;",
    'config["starter"]',
  ];

  assert.deepEqual(reads.map(readsTheHost), [true, true, true]);
});

test("aCatalogKeyIsNotAHostRead whenItEndsInTheWordEditor", () => {
  assert.equal(readsTheHost('t("code.editor") + `the editor`'), false);
});
