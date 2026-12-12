import { api, text } from "../core/api.js";

/** @typedef {import("../core/store.js").Task} Task */
/** @typedef {import("../core/store.js").Verb} Verb */
/** @typedef {import("../components/Pane.js").Shown} Shown */
/** @typedef {import("../components/Pane.js").Reading} Reading */
/** @typedef {import("../components/Pane.js").Peek & { id?: string }} Peeked */

/** @type {{ tab: string, read: { key: string | null, shown: Shown, stale: boolean }, asked: number, windowName: string | null, peeked: Peeked, again: () => void, viewer: Reading | null, picked: Map<string, string> }} */
export const state = {
  tab: "overview",
  read: { key: null, shown: null, stale: false },
  asked: 0,
  windowName: null,
  peeked: {},
  again: () => {},
  viewer: null,
  picked: new Map(),
};

/** @param {Task} task */
const artifacts = async (task) => {
  const id = encodeURIComponent(task.id);
  const names = await api(`/api/tasks/files?task=${id}`);
  const name = names.includes(state.picked.get(task.id))
    ? state.picked.get(task.id)
    : names[0];
  const rendered = name
    ? await api(`/api/tasks/file?task=${id}&name=${encodeURIComponent(name)}`)
    : null;
  return { names, name, html: rendered ? rendered.html : "" };
};

/**
 * @param {Task} task
 * @param {() => void} repaint
 */
export function glance(task, repaint) {
  if (state.tab === "session") {
    return;
  }
  api(`/api/tasks/screen?task=${encodeURIComponent(task.id)}`).then(
    ({ held, shown: screen }) => {
      state.peeked = {
        id: task.id,
        held,
        line: screen.trimEnd().split("\n").pop().trim(),
      };
      repaint();
    },
    () => {},
  );
}

/** @type {Record<string, (task: Task, offer?: Verb) => Promise<Shown>>} */
export const sources = {
  artifacts,
  diff: (task) => api(`/api/tasks/diff?task=${encodeURIComponent(task.id)}`),
  session: async () =>
    (await import("../terminal/session.js")).sessionOf(state.windowName),
  round: (task, offer) =>
    text(
      `/api/commands/${offer?.id}?about=${encodeURIComponent(task.alias || task.id)}`,
    ),
};
