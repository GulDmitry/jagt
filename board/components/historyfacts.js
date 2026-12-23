/**
 * @typedef {import("../core/store.js").Step} Step
 * @typedef {{ count: number, steps: Step[] }} Run
 */

const FIRST = 0;
const NEXT = 1;
const PAIR = 2;

/** @param {Step[]} steps @param {number} from @param {number} size */
const signature = (steps, from, size) =>
  JSON.stringify(
    steps
      .slice(from, from + size)
      .map(({ label, origin, role, status }) => [status, label, origin, role]),
  );

/** @param {Step[]} steps @param {number} at @param {number} size */
const copies = (steps, at, size) => {
  const pass = signature(steps, at, size);
  let count = NEXT;
  while (
    at + (count + NEXT) * size <= steps.length &&
    signature(steps, at + count * size, size) === pass
  ) {
    count += NEXT;
  }
  return count;
};

/** @param {Step[]} steps @param {number} at @returns {Run} */
const runAt = (steps, at) => {
  for (let size = NEXT; at + PAIR * size <= steps.length; size += NEXT) {
    const count = copies(steps, at, size);
    if (count > NEXT) {
      return { count, steps: steps.slice(at, at + size * count) };
    }
  }
  return { count: NEXT, steps: steps.slice(at, at + NEXT) };
};

/** @param {Step[]} steps oldest first, the opening step never in a run @returns {Run[]} newest first */
export const foldRuns = (steps) => {
  const runs = steps
    .slice(FIRST, NEXT)
    .map((step) => ({ count: NEXT, steps: [step] }));
  let at = NEXT;
  while (at < steps.length) {
    const run = runAt(steps, at);
    runs.push(run);
    at += run.steps.length;
  }
  return runs.reverse();
};

/** @param {Run} run */
export const passOf = ({ count, steps }) =>
  steps.slice(FIRST, steps.length / count);

/** @param {Run} run */
export const endsOf = ({ steps }) => [steps[FIRST], steps[steps.length - NEXT]];
