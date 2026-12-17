import { api, text } from "../core/api.js";

const FIRST = 0;

/** @typedef {import("../core/store.js").Task} Task */
/** @typedef {import("../core/store.js").Verb} Verb */
/** @typedef {import("../components/Pane.js").Shown} Shown */
/** @typedef {import("../components/Pane.js").Reading} Reading */
/** @typedef {import("../components/Pane.js").Peek & { id?: string }} Peeked */

/** @type {{ tab: string, read: { key: string | null, shown: Shown, stale: boolean }, asked: number, windowName: string | null, peeked: Peeked, again: () => void, viewer: Reading | null, picked: Map<string, string> }} */
export const state = {
  again: () => null,
  asked: 0,
  peeked: {},
  picked: new Map(),
  read: { key: null, shown: null, stale: false },
  tab: "overview",
  viewer: null,
  windowName: null,
};

/** @param {Task} task @param {string[]} names */
const nameFor = (task, names) => {
  const picked = state.picked.get(task.id);
  if (picked && names.includes(picked)) {
    return picked;
  }
  return names.at(FIRST);
};

/** @param {Task} task */
const artifacts = async (task) => {
  const id = encodeURIComponent(task.id);
  const names = await api(`/api/tasks/files?task=${id}`);
  const name = nameFor(task, names);
  let rendered = null;
  if (name) {
    rendered = await api(
      `/api/tasks/file?task=${id}&name=${encodeURIComponent(name)}`,
    );
  }
  return { html: rendered?.html ?? "", name, names };
};

/** @param {Task} task @param {() => void} repaint */
export const glance = (task, repaint) => {
  if (state.tab === "session") {
    return;
  }
  api(`/api/tasks/screen?task=${encodeURIComponent(task.id)}`).then(
    ({ held, shown: screen }) => {
      state.peeked = {
        held,
        id: task.id,
        line: screen.trimEnd().split("\n").pop().trim(),
      };
      repaint();
    },
    () => null,
  );
};

/** @type {Record<string, (task: Task, offer?: Verb) => Promise<Shown>>} */
export const sources = {
  artifacts,
  diff: (task) => api(`/api/tasks/diff?task=${encodeURIComponent(task.id)}`),
  round: (task, offer) =>
    text(
      `/api/commands/${offer?.id}?about=${encodeURIComponent(task.alias || task.id)}`,
    ),
  session: async () =>
    (await import("../terminal/session.js")).sessionOf(state.windowName),
};
