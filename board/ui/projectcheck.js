import { api, refusal } from "../core/api.js";
import { offerFolders, option } from "./projectfolders.js";
import { ProjectChecks } from "../components/ProjectChecks.js";
import { html } from "../components/html.js";
import { render } from "preact";

/** @typedef {{ lines: { ok: boolean, text: string }[], key?: string, baseBranch?: string, deployBranch?: string, verifyCommand?: string[], deployBranches?: string[] }} Reading */

const path = /** @type {HTMLInputElement} */ (
  document.getElementById("project-path")
);
const checks = /** @type {HTMLElement} */ (
  document.getElementById("project-checks")
);
const branches = /** @type {HTMLDataListElement} */ (
  document.getElementById("project-branches")
);
/** @type {["key" | "baseBranch" | "deployBranch", string][]} */
const suggested = [
  ["key", "project-key"],
  ["baseBranch", "project-base"],
  ["deployBranch", "project-deploy"],
];
const SETTLE = 400;
const LISTING = 150;
/** @type {{ due: number, listing: number, asked: number, own: () => string | null }} */
const state = {
  asked: 0,
  due: 0,
  listing: 0,
  own: () => null,
};

export const clear = () => render(null, checks);

/** @param {string} id @param {string} [value] */
const fill = (id, value) => {
  const field = /** @type {HTMLInputElement} */ (document.getElementById(id));
  if (!field.dataset.typed) {
    field.value = value || "";
  }
};

/**
 * @param {string} typed
 * @param {string | null} own
 */
const checkUrl = (typed, own) => {
  const url = `/api/projects/check?path=${encodeURIComponent(typed)}`;
  if (own) {
    return `${url}&own=${encodeURIComponent(own)}`;
  }
  return url;
};

/** @param {Reading} reading */
const showReading = (reading) => {
  render(html`<${ProjectChecks} lines=${reading.lines} />`, checks);
  suggested.forEach(([key, id]) => fill(id, reading[key]));
  fill("project-verify", (reading.verifyCommand || []).join(" "));
  branches.replaceChildren(
    ...(reading.deployBranches || []).map((name) => option(name, "")),
  );
};

/** @param {unknown} error */
const showRefusal = (error) =>
  render(
    html`<${ProjectChecks} lines=${[{ ok: false, text: refusal(error) }]} />`,
    checks,
  );

const stamp = () => {
  state.asked += 1;
  return state.asked;
};

export const read = async () => {
  const mine = stamp();
  if (!path.value.trim()) {
    clear();
    return;
  }
  try {
    /** @type {Reading} */
    const reading = await api(checkUrl(path.value.trim(), state.own()));
    if (mine === state.asked) {
      showReading(reading);
    }
  } catch (error) {
    if (mine === state.asked) {
      showRefusal(error);
    }
  }
};

/** Reads the typed path as it settles; `own()` names the project being edited, whose own key is not a clash. */
/** @param {() => string | null} own */
export const watchPath = (own) => {
  state.own = own;
  path.addEventListener("input", () => {
    clearTimeout(state.listing);
    state.listing = setTimeout(() => offerFolders(path.value), LISTING);
    clearTimeout(state.due);
    state.due = setTimeout(read, SETTLE);
  });
};
