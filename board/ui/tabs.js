import * as store from "../core/store.js";
import { glance, sources, state } from "./tabsources.js";
import { cause } from "../core/api.js";
import { t } from "../core/i18n.js";

/** @typedef {import("../core/store.js").Task} Task */
/** @typedef {import("../core/store.js").Verb} Verb */

export const forget = () => {
  state.asked += 1;
  state.read = { ...state.read, stale: true };
};

/** @param {Task} task */
export const peek = (task) => {
  if (state.peeked.id === task.id) {
    return state.peeked;
  }
  return {};
};

/** @param {string | null} name */
export const pickWindow = (name) => {
  state.windowName = name;
  forget();
};

export const current = () => state.tab;

/** @param {string} task @param {string} name */
export const pick = (task, name) => {
  state.tab = "artifacts";
  state.picked.set(task, name);
  forget();
};

const EVERY = 5000;

setInterval(() => state.again(), EVERY);

/** @param {string} id */
export const choose = (id) => {
  state.tab = id;
  if (id === "code" && state.viewer?.failure) {
    state.viewer = null;
  }
  if (id === "diff") {
    forget();
  }
};

/** @param {Task} task @param {() => void} repaint */
const arm = (task, repaint) => {
  state.again = () => {
    if (state.tab === "session") {
      forget();
      return repaint();
    }
    return glance(task, repaint);
  };
  if (state.peeked.id !== task.id) {
    glance(task, repaint);
  }
};

/** @param {() => void} repaint */
const codeView = (repaint) => {
  if (!state.viewer) {
    /** @param {import("../components/Pane.js").Reading} viewer */
    const loaded = (viewer) => {
      state.viewer = viewer;
      repaint();
    };
    import("../viewer/Code.js").then(loaded, (error) =>
      loaded({ failure: t("tabs.unread", { cause: cause(error) }) }),
    );
  }
  return state.viewer;
};

/** @param {Task} task */
const planned = (task) => {
  const source = sources[state.tab];
  if (!source || !task) {
    return null;
  }
  const offer = store.offerFor(task, state.tab);
  if (state.tab === "round" && !offer) {
    return null;
  }
  return { offer, source };
};

/** @param {string} key */
const keptFor = (key) => {
  if (state.read.key === key) {
    return state.read.shown;
  }
  return null;
};

const stamp = () => {
  state.asked += 1;
  return state.asked;
};

/** @param {NonNullable<ReturnType<typeof planned>>} plan @param {Task} task @param {string} key @param {() => void} repaint */
const reread = ({ offer, source }, task, key, repaint) => {
  const kept = keptFor(key);
  const mine = stamp();
  state.read = { key, shown: kept, stale: false };
  /** @param {typeof state.read.shown} shown */
  const settled = (shown) => {
    if (mine !== state.asked) {
      return;
    }
    state.read = { key, shown, stale: false };
    repaint();
  };
  source(task, offer)
    .then(settled)
    .catch((error) => settled(t("tabs.unread", { cause: cause(error) })));
  return kept;
};

/** @param {Task} task @param {() => void} repaint */
export const shown = (task, repaint) => {
  arm(task, repaint);
  if (state.tab === "code") {
    return codeView(repaint);
  }
  const plan = planned(task);
  if (!plan) {
    return null;
  }
  const key = `${state.tab}:${task.id}:${task.statusSince}`;
  if (state.read.key === key && !state.read.stale) {
    return state.read.shown;
  }
  return reread(plan, task, key, repaint);
};
