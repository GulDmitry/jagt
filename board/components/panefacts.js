/**
 * @typedef {import("./Pane.js").PaneCard} PaneCard
 * @typedef {import("./Pane.js").Window} Window
 * @typedef {import("./Pane.js").Peek} Peek
 */

/** @param {import("../core/store.js").Task} task */
export const editorVerb = (task) =>
  (task.actions || []).find((action) => action.id === "code");

/** @param {import("../core/store.js").Task} task */
export const sessionVerbs = (task) =>
  (task.actions || []).filter((action) => action.id === "refresh");

/** @param {Window | null} shown @param {Peek} peek @param {boolean} session */
const heldOf = (shown, peek, session) => {
  if (!session) {
    return peek.held;
  }
  if (shown) {
    return Boolean(shown.name) || shown.held;
  }
  return null;
};

/** @param {boolean} session @param {PaneCard} card @param {Peek} peek */
const lineOf = (session, card, peek) => {
  if (!session && card.task.owner === "AGENT" && peek.held) {
    return peek.line;
  }
  return "";
};

/** @param {string} tab @param {PaneCard} card @param {Window | null} shown @param {Peek} peek */
export const dockOf = (tab, card, shown, peek) => {
  const session = tab === "session";
  let named = null;
  if (session && shown) {
    named = shown.name;
  }
  const held = heldOf(shown, peek, session);
  return {
    canRun:
      !named && (card.task.actions || []).some((action) => action.id === "run"),
    line: lineOf(session, card, peek),
    named,
    off: held === false,
    under: Boolean(card.task.asking),
  };
};

/** @param {import("../core/store.js").Task} task */
export const optionsOf = (task) =>
  (task.options || []).map((text) => ({ picked: text === task.pick, text }));
