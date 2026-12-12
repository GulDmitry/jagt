/**
 * @typedef {{ seq: number, time: string, level: string, text: string[] }} Entry
 * @typedef {{ entries: Entry[], head: string[], latest: Entry | null }} State
 */

const ENTRY =
  /^(?:\d{4}-)?(?:\d\d-\d\d )?(?<time>\d\d:\d\d:\d\d)Z? (?<level>[A-Z]{4,5}) (?<text>.*)$/u;

/** @param {string} level */
export const broken = (level) => level === "WARN" || level === "ERROR";

/** @param {string} line @param {number} seq @returns {Entry | null} */
const entryOf = (line, seq) => {
  const match = ENTRY.exec(line);
  if (!match?.groups) {
    return null;
  }
  const { level, text, time } = match.groups;
  return { level, seq, text: [text], time };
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
 * @returns {{ entries: Entry[], head: string[] }}
 */
export const parse = (said) => {
  /** @type {State} */
  const state = { entries: [], head: [], latest: null };
  for (const line of said.split("\n")) {
    place(state, line);
  }
  return { entries: state.entries.reverse(), head: state.head };
};
