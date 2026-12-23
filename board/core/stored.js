/** @template T @param {string} key @param {T} fallback @returns {T} */
export const load = (key, fallback) => {
  try {
    return JSON.parse(localStorage.getItem(key) ?? "");
  } catch {
    return fallback;
  }
};

/** @param {string} key @param {unknown} value */
export const save = (key, value) => {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Storage blocked: the value lives as long as the page
  }
};
