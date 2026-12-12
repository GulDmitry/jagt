import { argv, stdout } from "node:process";
import { readFileSync, readdirSync } from "node:fs";
import { fileURLToPath } from "node:url";

const root = new URL("../", import.meta.url);
const docs = new URL("../docs/rules/", root);

/** @param {string} file */
const read = (file) => readFileSync(new URL(file, root), "utf8");

const css = () => read("app.css").replace(/\/\*[\s\S]*?\*\//gu, "");

const selectors = () =>
  [...css().matchAll(/(?<prelude>[^{};]+)\{/gu)]
    .flatMap((match) => Object.values(match.groups ?? {}))
    .map((prelude) => prelude.trim())
    .filter((prelude) => !/^(?:@|from\b|to\b|\d)/u.test(prelude));

export const classes = () => [
  ...new Set(
    selectors().flatMap((selector) =>
      [...selector.matchAll(/\.(?<name>-?[A-Za-z_][\w-]*)/gu)].flatMap(
        (match) => Object.values(match.groups ?? {}),
      ),
    ),
  ),
];

export const tokens = () => [
  ...new Set(
    [...css().matchAll(/(?<name>--[\w-]+)\s*:/gu)].flatMap((match) =>
      Object.values(match.groups ?? {}),
    ),
  ),
];

const SKIPPED =
  /^(?:node_modules|vendor|test|coverage|coverage-floors|styleguide)(?:\/|$)|^styleguide\.html$|\.config\.m?js$/u;

/** @param {RegExp} kind */
const boardFiles = (kind) =>
  readdirSync(root, { encoding: "utf8", recursive: true })
    .filter((file) => kind.test(file) && !SKIPPED.test(file))
    .sort();

export const boardSources = () => boardFiles(/\.(?:m?js|html)$/u);

export const stylesheets = () => boardFiles(/\.css$/u);

export const styleBookSources = () =>
  readdirSync(new URL("styleguide/", root), { encoding: "utf8" })
    .filter((file) => file.endsWith(".js"))
    .map((file) => `styleguide/${file}`)
    .sort();

export const components = () =>
  readdirSync(new URL("components/", root), { encoding: "utf8" })
    .filter((file) => /^[A-Z]\w*\.js$/u.test(file))
    .map((file) => `components/${file}`)
    .sort();

/** @param {string} file @returns {string[]} */
export const importsOf = (file) =>
  [
    ...read(file).matchAll(
      /(?:from\s+|import\s*\(?\s*)"(?<path>\.{1,2}\/[^"]+)"/gu,
    ),
  ]
    .flatMap((match) => Object.values(match.groups ?? {}))
    .map((path) =>
      new URL(path, new URL(file, root)).pathname.slice(root.pathname.length),
    );

/** @param {string} file @param {Set<string>} [seen] @returns {Set<string>} */
export const reachedFrom = (file, seen = new Set()) => {
  if (seen.has(file)) {
    return seen;
  }
  seen.add(file);
  importsOf(file).forEach((each) => reachedFrom(each, seen));
  return seen;
};

/** @param {string[]} files */
export const text = (files) => files.map(read).join("\n");

export const designFiles = () =>
  readdirSync(docs, { encoding: "utf8" })
    .filter((file) => /^design(?:-[\w-]+)?\.md$/u.test(file))
    .sort();

export const design = () =>
  designFiles()
    .map((file) => readFileSync(new URL(file, docs), "utf8"))
    .join("\n");

const INDENT = 2;
const [, entry] = argv;

if (entry === fileURLToPath(import.meta.url)) {
  stdout.write(
    `${JSON.stringify({ classes: classes(), components: components(), tokens: tokens() }, null, INDENT)}\n`,
  );
}
