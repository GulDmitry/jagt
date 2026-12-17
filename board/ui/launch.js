import * as projects from "./projects.js";
import * as store from "../core/store.js";
import { problem, send } from "./launchrequest.js";
import { submits } from "./submit.js";
import { t } from "../core/i18n.js";

const dialog = /** @type {HTMLDialogElement} */ (
  document.getElementById("launch-dialog")
);
const form = /** @type {HTMLFormElement} */ (document.getElementById("launch"));
const ref = /** @type {HTMLInputElement} */ (document.getElementById("ref"));
const strategy = /** @type {HTMLSelectElement} */ (
  document.getElementById("strategy")
);

export const open = () => {
  if (!dialog.open) {
    dialog.showModal();
  }
  ref.focus();
  projects.cards();
};

/** @type {HTMLElement} */ (document.getElementById("close-launch")).onclick =
  () => dialog.close();

form.addEventListener("keydown", (event) => {
  if (event.key === "Enter" && (event.metaKey || event.ctrlKey)) {
    event.preventDefault();
    form.requestSubmit();
  }
});

/** @type {{ rendered: string | null }} */
const state = {
  rendered: null,
};

const alternatives = /** @type {HTMLElement} */ (
  document.getElementById("launch-choices")
);

/** @param {{ id: string, hint: string }[]} choices */
const offerAlternatives = (choices) =>
  alternatives.replaceChildren(
    ...choices
      .filter((choice) => choice.id !== "fresh")
      .map((choice) => {
        const button = document.createElement("button");
        button.type = "button";
        button.id = `launch-${choice.id}`;
        button.textContent = choice.id;
        button.dataset.tip = choice.hint;
        button.onclick = () => {
          strategy.value = choice.id;
          form.requestSubmit();
        };
        return button;
      }),
  );

/** @param {{ id: string, hint: string }[]} choices */
const fillStrategies = (choices) => {
  strategy.replaceChildren(
    ...choices.map((choice) => new Option(choice.id, choice.id)),
  );
  offerAlternatives(choices);
  strategy.dataset.tip = choices
    .map((choice) => `${choice.id} — ${choice.hint}`)
    .join(" · ");
};

export const render = () => {
  const choices = store.branchStrategies();
  const signature = choices.map((choice) => choice.id).join("\n");
  if (state.rendered === signature) {
    return;
  }
  state.rendered = signature;
  const chosenBefore = strategy.value;
  fillStrategies(choices);
  if (choices.some((choice) => choice.id === chosenBefore)) {
    strategy.value = chosenBefore;
  }
};

const plan = /** @type {HTMLInputElement} */ (document.getElementById("plan"));
const notes = /** @type {HTMLInputElement} */ (
  document.getElementById("notes")
);

form.addEventListener("change", () =>
  /** @type {HTMLElement} */ (
    document.getElementById("launch-state")
  ).classList.remove("bad"),
);

submits(form, {
  done: () => {
    form.reset();
    projects.forget();
    dialog.close();
  },
  inline: (failure) => {
    alternatives.hidden =
      !(failure instanceof Error && "code" in failure) ||
      failure.code !== "BRANCH_EXISTS";
  },
  problem: () =>
    problem({
      chosen: projects.chosen(),
      notes: notes.value,
      planned: plan.checked,
      projectCount: store.projects().length,
      ticket: ref.value,
    }),
  send: () => {
    alternatives.hidden = true;
    return send({
      baseBranch: /** @type {HTMLInputElement} */ (
        document.getElementById("base-branch")
      ).value,
      notes: notes.value,
      planned: plan.checked,
      project: projects.chosen(),
      ref: ref.value,
      strategy: strategy.value,
    });
  },
  waiting: t("launch.starting"),
});
