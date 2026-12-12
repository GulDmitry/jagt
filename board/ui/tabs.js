import { cause } from "../core/api.js";
import { t } from "../core/i18n.js";
import * as store from "../core/store.js";
import { glance, sources, state } from "./tabsources.js";

/** @typedef {import("../core/store.js").Task} Task */
/** @typedef {import("../core/store.js").Verb} Verb */

/** @param {Task} task */
export const peek = (task) => (state.peeked.id === task.id ? state.peeked : {});

/** @param {string | null} name */
export const pickWindow = (name) => {
  state.windowName = name;
  forget();
};

export const current = () => state.tab;

/**
 * @param {string} task
 * @param {string} name
 */
export const pick = (task, name) => {
  state.picked.set(task, name);
  forget();
};

export const forget = () => {
  state.asked++;
  state.read = { ...state.read, stale: true };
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

/**
 * @param {Task} task
 * @param {() => void} repaint
 */
export function shown(task, repaint) {
  state.again = () =>
    state.tab === "session" ? (forget(), repaint()) : glance(task, repaint);
  if (state.peeked.id !== task.id) {
    glance(task, repaint);
  }
  if (state.tab === "code") {
    if (!state.viewer) {
      import("../viewer/Code.js").then(
        (loaded) => {
          state.viewer = loaded;
          repaint();
        },
        (e) => {
          state.viewer = { failure: t("tabs.unread", { cause: cause(e) }) };
          repaint();
        },
      );
    }
    return state.viewer;
  }
  const source = sources[state.tab];
  if (!source || !task) {
    return null;
  }
  const offer = store.offerFor(task, state.tab);
  if (state.tab === "round" && !offer) {
    return null;
  }
  const key = `${state.tab}:${task.id}:${task.statusSince}`;
  if (state.read.key === key && !state.read.stale) {
    return state.read.shown;
  }
  const kept = state.read.key === key ? state.read.shown : null;
  const mine = ++state.asked;
  state.read = { key, shown: kept, stale: false };
  source(task, offer)
    .then((said) => {
      if (mine !== state.asked) {
        return;
      }
      state.read = { key, shown: said, stale: false };
      repaint();
    })
    .catch((e) => {
      if (mine !== state.asked) {
        return;
      }
      state.read = {
        key,
        shown: t("tabs.unread", { cause: cause(e) }),
        stale: false,
      };
      repaint();
    });
  return kept;
}
