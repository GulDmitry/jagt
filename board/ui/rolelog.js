import { api } from "../core/api.js";

/** @type {{ role: string | null, lines: string[], next: number, repaint: () => void }} */
const state = { lines: [], next: 0, repaint: () => null, role: null };

/** @param {() => void} repaint */
export const onChange = (repaint) => {
  state.repaint = repaint;
};

export const open = () => state.role;
export const lines = () => state.lines;

/** @param {string} role */
export const follow = async (role) => {
  if (state.role !== role) {
    return;
  }
  const slice = await api(`/api/roles/${role}/log?after=${state.next}`).catch(
    () => null,
  );
  if (!slice || state.role !== role) {
    return;
  }
  state.lines = state.lines.concat(slice.lines);
  state.next = slice.next;
  state.repaint();
};

export const close = () => {
  Object.assign(state, { lines: [], next: 0, role: null });
};

/** @param {string} role */
export const toggle = (role) => {
  if (state.role === role) {
    close();
    state.repaint();
    return;
  }
  Object.assign(state, { lines: [], next: 0, role });
  state.repaint();
  follow(role);
};
