import * as store from "../core/store.js";
import { api, refusal } from "../core/api.js";
import { make, span } from "../core/dom.js";
import { t } from "../core/i18n.js";

const group = /** @type {HTMLElement} */ (document.getElementById("project"));
/** @type {{ rendered: string | null }} */
const state = {
  rendered: null,
};

/** @param {string} selector */
const boxes = (selector) =>
  [...group.querySelectorAll(selector)].filter(
    (box) => box instanceof HTMLInputElement,
  );

// The order they were ticked in is not kept, so the CONFIGURED order decides which repository the agent's
export const chosen = () => {
  const ticked = new Set(boxes("input:checked").map((box) => box.value));
  return store
    .projects()
    .filter((project) => ticked.has(project))
    .join(",");
};

export const forget = () => {
  boxes("input").forEach((box) => {
    box.checked = false;
  });
};

/** @param {Record<string, string | string[]>} card */
const said = (card) =>
  Object.entries(card)
    .filter(([, value]) => value?.length)
    .map(([name, value]) => `${name}: ${[value].flat().join(", ")}`)
    .join("\n");

/** @param {Element} label */
const cardOf = (label) => {
  const { value: key } = /** @type {HTMLInputElement} */ (
    label.firstElementChild
  );
  return api(`/api/projects/${encodeURIComponent(key)}/card`)
    .then(said, (error) => `${key}: ${refusal(error)}`)
    .then((tip) => {
      /** @type {HTMLElement} */ (label).dataset.tip = tip;
    });
};

export const cards = () =>
  Promise.all([...group.querySelectorAll("label")].map(cardOf));

/** @param {string} project @param {Set<string>} ticked */
const projectBox = (project, ticked) => {
  const box = Object.assign(document.createElement("input"), {
    name: "project",
    type: "checkbox",
    value: project,
  });
  box.checked = ticked.has(project);
  return make("label", "checkbox", "", box, ` ${project}`);
};

/** @param {string[]} byName @param {Set<string>} ticked */
const projectBoxes = (byName, ticked) => {
  if (byName.length) {
    return byName.map((project) => projectBox(project, ticked));
  }
  return [span("muted", t("launch.no-projects"))];
};

export const render = () => {
  const configured = store.projects();
  const signature = configured.join("\n");
  if (state.rendered === signature) {
    // A rebuild under a human ticking boxes would drop the ticks
    return;
  }
  state.rendered = signature;
  const ticked = new Set(chosen().split(",").filter(Boolean));
  const byName = [...configured].sort((left, right) =>
    left.localeCompare(right, "en"),
  );
  group.replaceChildren(...projectBoxes(byName, ticked));
};
