import { api, refusal } from "../core/api.js";
import { labelOf, paint, unread } from "./settings-view.js";
import { runGlobal } from "./verbs.js";
import { t } from "../core/i18n.js";
import { toast } from "./toast.js";

/** @typedef {import("./settings-rows.js").Setting} Setting */

const dialog = /** @type {HTMLDialogElement} */ (
  document.getElementById("settings-dialog")
);
const body = /** @type {HTMLElement} */ (
  document.getElementById("settings-body")
);
const restartBar = /** @type {HTMLElement} */ (
  document.getElementById("settings-restart")
);
/** @type {{ waiting: Set<string> }} */
const state = { waiting: new Set() };

const paintRestart = () => {
  restartBar.classList.toggle("waiting", Boolean(state.waiting.size));
  /** @type {HTMLElement} */ (
    document.getElementById("settings-restart-text")
  ).textContent = t("settings.restart", {
    keys: [...state.waiting].join(", "),
  });
};

/** @param {() => Promise<void>} reload */
const changing =
  (reload) =>
  async (/** @type {Setting} */ setting, /** @type {unknown} */ value) => {
    try {
      const result = await api("/api/settings", {
        body: JSON.stringify({
          key: setting.key,
          value,
        }),
        headers: { "Content-Type": "application/json" },
        method: "PUT",
      });
      toast(result.message);
      body
        .querySelector(`[data-key="${setting.key}"] .hint`)
        ?.replaceChildren(t("settings.set"));
      if (result.restart) {
        state.waiting.add(labelOf(setting.key));
        paintRestart();
      }
    } catch (error) {
      toast(refusal(error), true);
      await reload();
    }
  };

const load = async () => {
  try {
    paint(body, await api("/api/settings"), changing(load));
  } catch (error) {
    unread(body, refusal(error));
  }
};

document.addEventListener("settings-open", () => {
  if (!dialog.open) {
    dialog.showModal();
  }
  load();
});
document
  .getElementById("project-dialog")
  ?.addEventListener("close", () => dialog.open && load());
/** @type {HTMLElement} */ (document.getElementById("close-settings")).onclick =
  () => dialog.close();
/** @type {HTMLElement} */ (
  document.getElementById("settings-restart-go")
).onclick = () => runGlobal("restart");
