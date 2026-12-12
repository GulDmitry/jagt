import { api } from "../core/api.js";
import { fieldOf } from "../core/dom.js";
import { sending } from "./submit.js";
import { t } from "../core/i18n.js";

const form = /** @type {HTMLFormElement} */ (
  document.getElementById("project-form")
);

/** @param {string} name */
const said = (name) => fieldOf(form, name).value.trim();
/** @param {string} name */
const list = (name) => {
  const each = said(name)
    .split(",")
    .map((one) => one.trim())
    .filter(Boolean);
  if (each.length) {
    return each;
  }
  return null;
};

/** @param {string | null} key */
const urlFor = (key) => {
  if (key) {
    return `/api/projects/${encodeURIComponent(key)}`;
  }
  return "/api/projects";
};

const verifyWords = () => {
  if (said("verify")) {
    return said("verify").split(/\s+/u);
  }
  return null;
};

/**
 * The form adds a project, or saves `editing()`'s; `done` runs once the backend took it.
 * @param {{ editing: () => string | null, done: () => void }} handlers
 */
export const save = ({ editing, done }) => {
  form.onsubmit = (event) => {
    event.preventDefault();
    const key = editing();
    return sending(form, {
      done,
      send: () =>
        api(urlFor(key), {
          body: JSON.stringify({
            about: said("about") || null,
            baseBranch: said("baseBranch"),
            deployBranch: said("deployBranch") || null,
            humanPaths: list("humanPaths"),
            key: said("key"),
            labels: list("labels"),
            path: said("path"),
            verifyCommand: verifyWords(),
          }),
          headers: { "Content-Type": "application/json" },
          method: ["POST", "PUT"][Number(Boolean(key))],
        }),
      waiting: t(["project.adding", "project.saving"][Number(Boolean(key))]),
    });
  };
};
