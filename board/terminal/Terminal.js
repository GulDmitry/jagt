import { NO_WINDOW, resized, streamUrl, typed } from "./stream.js";
import { html, when } from "../components/html.js";
import { useEffect, useRef, useState } from "preact/hooks";
import { load } from "./xterm.js";
import { t } from "../core/i18n.js";

/** @typedef {{ task: string, name: string | null | undefined }} Target */

document.head.append(
  ...["../vendor/xterm/xterm.css", "./terminal.css"].map((href) =>
    Object.assign(document.createElement("link"), {
      href: new URL(href, import.meta.url).href,
      rel: "stylesheet",
    }),
  ),
);

/** @param {import("./xterm.js").Xterm} term @param {Target} target @param {() => void} gone */
const connect = (term, target, gone) => {
  const socket = new WebSocket(
    streamUrl(location, target, { cols: term.cols, rows: term.rows }),
  );
  socket.binaryType = "arraybuffer";
  socket.onmessage = (event) => term.write(new Uint8Array(event.data));
  socket.onclose = (event) => {
    if (event.code === NO_WINDOW) {
      gone();
    }
  };
  const send = (/** @type {string} */ frame) => {
    if (socket.readyState === WebSocket.OPEN) {
      socket.send(frame);
    }
  };
  term.onData((data) => send(typed(data)));
  term.onResize((size) => send(resized(size)));
  return socket;
};

/** @param {Element} mount @param {Target} target @param {() => void} gone */
const attach = async (mount, target, gone) => {
  const { terminal, fit } = await load();
  const term = terminal();
  const sizer = fit();
  term.loadAddon(sizer);
  term.open(mount);
  sizer.fit();
  const socket = connect(term, target, gone);
  const observer = new ResizeObserver(() => sizer.fit());
  observer.observe(mount);
  return () => {
    observer.disconnect();
    socket.onclose = null;
    socket.close();
    term.dispose();
  };
};

/** @param {Target} props */
export const Terminal = ({ task, name }) => {
  const host = useRef(/** @type {HTMLDivElement | null} */ (null));
  const [gone, setGone] = useState(false);
  useEffect(() => {
    const mount = /** @type {HTMLDivElement} */ (host.current);
    setGone(false);
    let live = true;
    const attached = attach(mount, { name, task }, () => live && setGone(true));
    return () => {
      live = false;
      attached.then((detach) => detach());
    };
  }, [task, name]);
  // The host stays mounted while gone, so picking another window has somewhere to attach.
  return html`${when(gone, html`<p class="muted">${t("pane.no-window")}</p>`)}
    <div class="terminal-host" ref=${host} hidden=${gone}></div>`;
};
