import { readFileSync, readdirSync } from "node:fs";
import assert from "node:assert/strict";
import { test } from "node:test";

const root = new URL("../", import.meta.url);

/** @type {{include: string[], excludeReasons: Record<string, string>}} */
const rc = JSON.parse(readFileSync(new URL(".c8rc.json", root), "utf8"));

const sources = readdirSync(root, { encoding: "utf8", recursive: true })
  .filter((file) => /\.m?js$/u.test(file))
  .filter(
    (file) =>
      !/^(?:node_modules|vendor|test|coverage|coverage-floors)\//u.test(file),
  )
  .filter((file) => !/(?:\.config|^\.htmlvalidate)\.m?js$/u.test(file))
  .sort();

test("everyBoardSourceIsGatedOrExcludedWithItsReason", () => {
  const unaccounted = sources.filter(
    (file) => !rc.include.includes(file) && !rc.excludeReasons[file],
  );

  assert.deepEqual(unaccounted, []);
});

test("noExclusionIsStaleOrAlsoIncluded", () => {
  const stale = Object.keys(rc.excludeReasons).filter(
    (file) => !sources.includes(file) || rc.include.includes(file),
  );

  assert.deepEqual(stale, []);
});

test("everyIncludedFileExists", () => {
  const missing = rc.include.filter((file) => !sources.includes(file));

  assert.deepEqual(missing, []);
});

const BROWSER_GLOBAL =
  /\b(?:document|window|localStorage|sessionStorage|navigator|location|EventSource|WebSocket|MutationObserver|ResizeObserver|IntersectionObserver|requestAnimationFrame|matchMedia|customElements|Element|HTMLElement|HTMLInputElement|HTMLFormElement|HTMLDialogElement|HTMLButtonElement|HTMLSelectElement|ParentNode|Event|KeyboardEvent|MouseEvent|CustomEvent|MessageEvent|FormData|Node|DOMParser|getComputedStyle|alert|confirm)\b/u;

const importsOf = (/** @type {string} */ file) =>
  [
    ...readFileSync(new URL(file, root), "utf8").matchAll(
      /(?:from\s+|import\s*\(?\s*)"(?<path>\.{1,2}\/[^"]+)"/gu,
    ),
  ]
    .flatMap((match) => Object.values(match.groups ?? {}))
    .map((path) =>
      new URL(path, new URL(file, root)).pathname.slice(root.pathname.length),
    );

const RENDERER = /from\s+"(?:preact|htm)"/u;

test("noExcusedFileReachesNeitherABrowserGlobalNorAnExcusedFile", () => {
  const needless = Object.keys(rc.excludeReasons).filter(
    (file) =>
      sources.includes(file) &&
      !BROWSER_GLOBAL.test(readFileSync(new URL(file, root), "utf8")) &&
      !RENDERER.test(readFileSync(new URL(file, root), "utf8")) &&
      !importsOf(file).some((path) => path in rc.excludeReasons),
  );

  assert.deepEqual(needless, []);
});
