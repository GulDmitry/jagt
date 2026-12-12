import { when } from "../components/html.js";

/**
 * @typedef {{ start: number, count: number, lines: string[] }} Hunk
 * @typedef {{ path: string, added: number, removed: number, hunks: Hunk[], gone: boolean }} Changed
 */

const HUNK = /^@@ -\d+(?:,\d+)? \+(?<start>\d+)(?:,(?<count>\d+))? @@/u;
const HEADER = /^diff --\w+ /u;
const BODY = /^[ +-]/u;
const TARGET = "+++ b/";
const SOURCE = " b/";
const FIRST_LINE = 1;

/**
 * @param {string} piece
 * @returns {Hunk}
 */
const hunkOf = (piece) => {
  const [header, ...body] = piece.split("\n");
  const { count, start } = /** @type {{ groups: Record<string, string> }} */ (
    HUNK.exec(header)
  ).groups;
  return {
    count: Number(count ?? "1"),
    lines: body.filter((line) => BODY.test(line)),
    start: Number(start),
  };
};

/**
 * @param {string} block
 * @returns {Changed}
 */
const fileOf = (block) => {
  const [head, ...pieces] = block.split(/^(?=@@ )/mu);
  const [first, ...rest] = head.split("\n");
  const target = rest.find((line) => line.startsWith("+++ ")) ?? "";
  const gone = target === "+++ /dev/null";
  const hunks = pieces.filter((piece) => HUNK.test(piece)).map(hunkOf);
  const lines = hunks.flatMap((hunk) => hunk.lines);
  return {
    added: lines.filter((line) => line.startsWith("+")).length,
    gone,
    hunks,
    path: when(
      target && !gone,
      target.slice(TARGET.length),
      first.slice(first.lastIndexOf(SOURCE) + SOURCE.length),
    ),
    removed: lines.filter((line) => line.startsWith("-")).length,
  };
};

// One unified diff as its files: path, the lines each side counts, and the hunks that rebuild the old text.
/**
 * @param {string} diff
 * @returns {Changed[]}
 */
export const files = (diff) =>
  diff
    .split(/^(?=diff --\w+ )/mu)
    .filter((block) => HEADER.test(block))
    .map(fileOf);

// The text before the change, from the text after it and the hunks.
/**
 * @param {string} current
 * @param {Hunk[]} hunks
 */
export const original = (current, hunks) => {
  const now = current.split("\n");
  const { at, out } = hunks.reduce((state, hunk) => {
    const from = when(hunk.count, hunk.start - FIRST_LINE, hunk.start);
    return {
      at: from + hunk.lines.filter((line) => !line.startsWith("-")).length,
      out: [
        ...state.out,
        ...now.slice(state.at, from),
        ...hunk.lines
          .filter((line) => !line.startsWith("+"))
          .map((line) => line.replace(/^./u, "")),
      ],
    };
  }, /** @type {{ at: number, out: string[] }} */ ({ at: 0, out: [] }));
  return [...out, ...now.slice(at)].join("\n");
};
