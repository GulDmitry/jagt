/** @param {string[]} projects */
export const byName = (projects) =>
  [...projects].sort((left, right) => left.localeCompare(right, "en"));
