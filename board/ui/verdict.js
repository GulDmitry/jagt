import * as store from "../core/store.js";
import { verdictOf } from "../core/grammar.js";

export const ask = /** @type {HTMLInputElement} */ (
  document.getElementById("ask")
);
const verdict = /** @type {HTMLElement} */ (
  document.getElementById("palette-state")
);

export const refreshSuggestions = () => {
  /** @type {HTMLElement} */ (
    document.getElementById("ask-options")
  ).replaceChildren(
    ...store.verbs().map((verb) =>
      Object.assign(document.createElement("option"), {
        label: verb.hint,
        value: verb.id,
      }),
    ),
  );
};

export const judge = () => {
  const { kind, text } = verdictOf(ask.value.trim());
  verdict.classList.remove("ok", "bad");
  if (kind) {
    verdict.classList.add(kind);
  }
  verdict.textContent = text;
};
