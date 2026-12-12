import * as store from "../core/store.js";
import { api, cause } from "../core/api.js";
import { boardArrived } from "./refresh.js";
import { t } from "../core/i18n.js";
import { toast } from "./toast.js";

/** @type {{ failed: boolean, read: () => unknown }} */
const state = { failed: false, read: () => null };
/** @type {Promise<void>} */
const verbsArrived = new Promise((resolve) => {
  state.read = resolve;
});

/** @type {Promise<unknown>} */
export const stateArrived = Promise.all([verbsArrived, boardArrived]);

export const refreshVerbs = async () => {
  try {
    store.set({ verbs: await api("/api/commands") });
    state.failed = false;
  } catch (error) {
    store.set({ verbs: [] });
    if (!state.failed) {
      toast(t("refresh.commands", { cause: cause(error) }), true);
    }
    state.failed = true;
  } finally {
    state.read();
  }
};
