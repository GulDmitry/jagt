import * as store from "../core/store.js";
import { closest, make, span } from "../core/dom.js";

const toggle = /** @type {HTMLElement} */ (
  document.getElementById("reports-toggle")
);
const list = /** @type {HTMLElement} */ (document.getElementById("reports"));

export const close = () => {
  const wasOpen = !list.hidden;
  list.hidden = true;
  toggle.setAttribute("aria-expanded", "false");
  return wasOpen;
};

const open = () => {
  list.hidden = false;
  toggle.setAttribute("aria-expanded", "true");
  list.querySelector("button")?.focus();
};

/** @type {{ picked: (verb: string) => void }} */
const state = {
  picked: () => null,
};

/** @param {(verb: string) => void} pick */
export const onPick = (pick) => {
  state.picked = pick;
};

export const render = () =>
  list.replaceChildren(
    ...store
      .verbs()
      .filter((verb) => verb.report && !verb.aboutOneTask)
      .map((verb) => {
        const button = make(
          "button",
          "",
          verb.id.replace(/^./u, (first) => first.toUpperCase()),
          span("muted", verb.hint),
        );
        button.id = `show-${verb.id}`;
        button.dataset.verb = verb.id;
        return button;
      }),
  );

toggle.onclick = () => {
  if (list.hidden) {
    return open();
  }
  return close();
};
list.addEventListener("click", (event) => {
  const button = closest(event, "button");
  if (!button) {
    return;
  }
  close();
  state.picked(/** @type {string} */ (button.dataset.verb));
});
document.addEventListener("pointerdown", (event) => {
  if (!list.hidden && !closest(event, ".menu")) {
    close();
  }
});
