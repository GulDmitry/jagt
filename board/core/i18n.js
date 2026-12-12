/** @param {string} file @param {any} [fallback] @returns {Promise<any[]>} */
const read = (file, fallback = {}) =>
  Promise.all(
    ["i18n", "user/i18n"].map((dir) =>
      fetch(`${dir}/${file}.json`).then(
        (response) => {
          if (response.ok) {
            return response.json();
          }
          return fallback;
        },
        () => fallback,
      ),
    ),
  );
/** @param {string} code @returns {Promise<Record<string, string>>} */
const get = (code) =>
  read(code).then(([shipped, user]) => ({ ...shipped, ...user }));

const chosenLanguage = { code: "en" };
try {
  chosenLanguage.code = localStorage.lang || chosenLanguage.code;
} catch {
  /* English */
}
const [english, chosen] = await Promise.all([
  get("en"),
  get(chosenLanguage.code),
]);

/** @type {Record<string, string>} */
const platform = { mod: "Ctrl+" };
if (/Mac|iPhone|iPad/u.test(navigator.userAgent)) {
  platform.mod = "⌘";
}

/** @param {string} key @param {Record<string, string | number | undefined>} [values] */
const translate = (key, values = {}) =>
  (chosen[key] ?? english[key] ?? key).replace(
    /\{(?<name>\w+)\}/gu,
    (hole, name) => String(values[name] ?? platform[name] ?? hole),
  );

export const current = () => chosenLanguage.code;

/** @param {string} next */
export const choose = (next) => {
  try {
    localStorage.lang = next;
  } catch {
    /* Until reload */
  }
};

export const languages = () =>
  read("index", []).then((lists) =>
    Promise.all(
      [...new Set(lists.flat())].sort().map((one) =>
        get(one).then((words) => ({
          code: one,
          name: words["language.name"] || one,
        })),
      ),
    ),
  );

export { translate as t };
