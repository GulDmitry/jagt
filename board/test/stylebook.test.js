import {
  boardSources,
  classes,
  components,
  design,
  reachedFrom,
  stylesheets,
  text,
  tokens,
} from "./inventory.js";
import assert from "node:assert/strict";
import { test } from "node:test";

const COMMENT = /\/\*[\s\S]*?\*\/|<!--[\s\S]*?-->|(?<=^|\s)\/\/.*$/gmu;

test("everyClassIsUsedByTheBoard whenAppCssStylesIt", () => {
  const quoted = new Set(
    boardSources()
      .map((file) => text([file]).replace(COMMENT, ""))
      .flatMap((source) => [
        ...source.matchAll(/"(?<literal>[^"\n]*)"/gu),
        ...source.replace(/"[^"\n]*"/gu, "").matchAll(/`(?<literal>[^`]*)`/gu),
      ])
      .flatMap((match) => Object.values(match.groups ?? {}))
      .flatMap((literal) => literal.split(/[^\w-]+/u)),
  );

  const unused = classes().filter((name) => !quoted.has(name));

  assert.deepEqual(unused, []);
});

test("everyTokenIsReadByAStyle whenAppCssDefinesIt", () => {
  const styles = text([...stylesheets(), ...boardSources()]);

  const unread = tokens().filter((name) => !styles.includes(`var(${name})`));

  assert.deepEqual(unread, []);
});

test("everyClassIsDescribedInTheDesignCode whenAppCssStylesIt", () => {
  const described = design();

  const undescribed = classes().filter(
    (name) => !new RegExp(`\\.${name}(?![\\w-])`, "u").test(described),
  );

  assert.deepEqual(undescribed, []);
});

test("everyTokenIsDescribedInTheDesignCode whenAppCssDefinesIt", () => {
  const described = design();

  const undescribed = tokens().filter(
    (name) => !new RegExp(`${name}(?![\\w-])`, "u").test(described),
  );

  assert.deepEqual(undescribed, []);
});

test("everyComponentIsDrawnInTheStyleBook whenTheBoardHasIt", () => {
  const drawn = reachedFrom("styleguide/index.js");

  const undrawn = components().filter((file) => !drawn.has(file));

  assert.deepEqual(undrawn, []);
});
