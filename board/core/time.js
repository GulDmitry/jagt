/** @param {Intl.DateTimeFormatOptions} options */
const format = (options) =>
  new Intl.DateTimeFormat("en-GB", {
    hourCycle: "h23",
    timeZone: "UTC",
    ...options,
  });

const SECONDS = format({
  hour: "2-digit",
  minute: "2-digit",
  second: "2-digit",
});
const MINUTES = format({ hour: "2-digit", minute: "2-digit" });
const DAY_AND_MINUTES = format({
  day: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  month: "short",
});
const FULL = format({
  day: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  month: "short",
  year: "numeric",
});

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
