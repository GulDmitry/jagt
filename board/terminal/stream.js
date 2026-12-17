import { when } from "../components/html.js";

export const NO_WINDOW = 4404;

/**
 * @param {{ protocol: string, host: string }} where
 * @param {{ task?: string, name?: string | null }} target
 * @param {{ cols: number, rows: number }} size
 */
export const streamUrl = (where, target, size) => {
  const query = new URLSearchParams(
    when(target.name, { name: target.name }, { task: target.task ?? "" }),
  );
  query.set("cols", String(size.cols));
  query.set("rows", String(size.rows));
  const scheme = { "https:": "wss:" }[where.protocol] ?? "ws:";
  return `${scheme}//${where.host}/api/windows/stream?${query}`;
};

/** @param {string} data */
export const typed = (data) => JSON.stringify({ data, type: "data" });

/** @param {{ cols: number, rows: number }} size */
export const resized = ({ cols, rows }) =>
  JSON.stringify({ cols, rows, type: "resize" });
