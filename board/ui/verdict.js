import * as store from "../core/store.js";
import { byId } from "../core/dom.js";
import { verdictOf } from "../core/grammar.js";

/** @type {HTMLInputElement} */
export const ask = byId("ask");
const verdict = byId("palette-state");

export const refreshSuggestions = () => {
  byId("ask-options").replaceChildren(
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
