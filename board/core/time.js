/** @param {Intl.DateTimeFormatOptions} options */
const format = (options) =>
  new Intl.DateTimeFormat("en-GB", {
    hourCycle: "h23",
    timeZone: "UTC",
    ...options,
  });

/** @type {Intl.DateTimeFormatOptions} */
const CLOCK = { hour: "2-digit", minute: "2-digit" };
/** @type {Intl.DateTimeFormatOptions} */
const DAY = { day: "numeric", month: "short" };
const SECONDS = format({ ...CLOCK, second: "2-digit" });
const MINUTES = format(CLOCK);
const DAY_AND_MINUTES = format({ ...CLOCK, ...DAY });
const FULL = format({ ...CLOCK, ...DAY, year: "numeric" });

/** @typedef {number | Date} Instant */

/** @param {Instant} at */
export const withSeconds = (at) => SECONDS.format(at);
/** @param {Instant} at */
export const minutes = (at) => MINUTES.format(at);
/** @param {Instant} at */
export const dayAndMinutes = (at) => DAY_AND_MINUTES.format(at);
/** @param {Instant} at */
export const full = (at) => `${FULL.format(at)} UTC`;
const DAY_START = 0;
const DAY_END = 10;

/** @param {Instant} at */
const dayOf = (at) => new Date(at).toISOString().slice(DAY_START, DAY_END);

/** @param {Instant} first @param {Instant} second */
export const sameDay = (first, second) => dayOf(first) === dayOf(second);

/** @param {Instant} at @param {Instant} now */
export const stamp = (at, now) => {
  if (sameDay(at, now)) {
    return minutes(at);
  }
  return dayAndMinutes(at);
};
