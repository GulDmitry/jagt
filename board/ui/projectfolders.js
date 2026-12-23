import { api } from "../core/api.js";
import { byId } from "../core/dom.js";
import { t } from "../core/i18n.js";

/** @type {HTMLDataListElement} */
const folders = byId("project-folders");
const state = { listed: 0 };

/** @param {string} value @param {string} label */
export const option = (value, label) =>
  Object.assign(document.createElement("option"), { label, value });

/** @typedef {{ name: string, repository?: boolean }} Folder */

/** @param {Folder} each */
const repositoryLabel = (each) => {
  if (each.repository) {
    return t("project.repository");
  }
  return "";
};

/**
 * @param {string} typed
 * @param {Folder[]} found
 */
const folderOptions = (typed, found) => {
  const parent = typed.replace(/[^/]*$/u, "");
  return found.map((each) =>
    option(`${parent}${each.name}/`, repositoryLabel(each)),
  );
};

/** @param {string} typed */
const foldersUnder = async (typed) => {
  try {
    /** @type {Folder[]} */
    const found = await api(
      `/api/projects/dirs?under=${encodeURIComponent(typed)}`,
    );
    return folderOptions(typed, found);
  } catch {
    return [];
  }
};

/** @param {string} typed */
export const offerFolders = async (typed) => {
  state.listed += 1;
  const mine = state.listed;
  /** @type {HTMLOptionElement[]} */
  let offered = [];
  if (typed.includes("/")) {
    offered = await foldersUnder(typed);
  }
  if (mine === state.listed) {
    folders.replaceChildren(...offered);
  }
};
