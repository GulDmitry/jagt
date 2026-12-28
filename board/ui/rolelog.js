import { api } from "../core/api.js";

/** @type {{ role: string | null, lines: string[], next: number, filter: string, repaint: () => void }} */
const state = {
  filter: "",
  lines: [],
  next: 0,
  repaint: () => null,
  role: null,
};

/** @param {string | null} role */
const reset = (role) =>
  Object.assign(state, { filter: "", lines: [], next: 0, role });

/** @param {() => void} repaint */
export const onChange = (repaint) => {
  state.repaint = repaint;
};

export const open = () => state.role;
export const lines = () => state.lines;
export const filter = () => state.filter;

export const shown = () =>
  state.lines.filter((line) =>
    line.toLowerCase().includes(state.filter.trim().toLowerCase()),
  );

/** @param {{ target: { value: string } }} typed */
export const filterBy = ({ target }) => {
  state.filter = target.value;
  state.repaint();
};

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
  reset(null);
};

/** @param {string} role */
export const toggle = (role) => {
  if (state.role === role) {
    close();
    state.repaint();
    return;
  }
  reset(role);
  state.repaint();
  follow(role);
};
