/**
 * @typedef {{ seq: number, time: string, level: string, text: string[], about: import("./tasklink.js").About | null }} Entry
 * @typedef {{ time: string, level: string, message: string, about: import("./tasklink.js").About | null }} Row
 * @typedef {{ entries: Entry[], head: string[], latest: Entry | null }} State
 */

const ENTRY =
  /^(?:\d{4}-)?(?:\d\d-\d\d )?(?<time>\d\d:\d\d:\d\d)Z? (?<level>[A-Z]{4,5}) (?<text>.*)$/u;

/** @param {string} level */
export const broken = (level) => level === "WARN" || level === "ERROR";

/** @param {string} line @param {number} seq */
const entryOf = (line, seq) => {
  const match = ENTRY.exec(line);
  if (!match?.groups) {
    return null;
  }
  const { level, text, time } = match.groups;
  return { about: null, level, seq, text: [text], time };
};

/** @param {State} state @param {string} line */
const place = (state, line) => {
  const fresh = entryOf(line, state.entries.length);
  if (fresh) {
    state.latest = fresh;
    state.entries.push(fresh);
  } else if (state.latest) {
    state.latest.text.push(line);
  } else {
    state.head.push(line);
  }
};

/**
 * Entries newest first, each holding its own wrapped lines; `seq` counts from the oldest and stays put as newer
 * ones arrive; `head` is what precedes the first entry.
 * @param {string} said
 */
export const parse = (said) => {
  /** @type {State} */
  const state = { entries: [], head: [], latest: null };
  for (const line of said.split("\n")) {
    place(state, line);
  }
  return { entries: state.entries.reverse(), head: state.head };
};

/** Rows the board itself kept, newest first, each with the task it names. @param {Row[]} rows */
const ofRows = (rows) => ({
  entries: rows
    .map(({ about, level, message, time }, seq) => ({
      about,
      level,
      seq,
      text: message.split("\n"),
      time,
    }))
    .reverse(),
  head: [],
});

/** @param {{ said: string, rows?: Row[] }} source */
export const read = ({ said, rows }) => {
  if (rows) {
    return ofRows(rows);
  }
  return parse(said);
};
