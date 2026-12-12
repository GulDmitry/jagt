import * as rolelog from "./rolelog.js";
import * as tabs from "./tabs.js";
import { loadVerbs, readBoard } from "./load.js";
import { connected } from "./connection.js";
import { repaintReport } from "./dialogs.js";

const reloadOnceNoDialogIsOpen = () => {
  const open = document.querySelector("dialog[open]");
  if (open) {
    open.addEventListener("close", reloadOnceNoDialogIsOpen, { once: true });
  } else {
    window.location.reload();
  }
};

const FIRST_BEAT = 20000;
const BACKOFF = 2;
const RETRY_CAP = 30000;
const STALL_BEATS = 2.5;

const state = {
  retryIn: 1000,
  servedBy: null,
};

/** @param {() => void} again */
const retry = (again) => {
  setTimeout(again, state.retryIn);
  state.retryIn = Math.min(state.retryIn * BACKOFF, RETRY_CAP);
};

// The server's beat interval until its first beat says it: a connect that never answers is retried too.

export const listen = () => {
  const events = new EventSource("/api/events");
  let silence = 0;
  const watch = (/** @type {number} */ interval) => {
    clearTimeout(silence);
    silence = setTimeout(() => {
      events.close();
      connected(false);
      retry(listen);
    }, interval * STALL_BEATS);
  };
  watch(FIRST_BEAT);
  events.addEventListener("open", (event) => {
    if (event instanceof MessageEvent) {
      if (state.servedBy && state.servedBy !== event.data) {
        reloadOnceNoDialogIsOpen();
      }
      state.servedBy = event.data;
      return;
    }
    state.retryIn = 1000;
    connected(true);
    loadVerbs();
    readBoard();
  });
  // A connection a sleeping laptop dropped stays open to the page: two missed beats are what says it is gone.
  events.addEventListener("beat", (beat) => watch(Number(beat.data)));
  events.addEventListener("changed", () => {
    tabs.forget();
    readBoard();
    repaintReport();
  });
  // A role's log gained a line: the open one reads what is new.
  events.addEventListener("role-log", (line) => {
    if (line instanceof MessageEvent) {
      rolelog.follow(line.data);
    }
  });
  // A refused connect is final for an EventSource; only a new one tries again.
  events.onerror = () => {
    connected(false);
    if (events.readyState === EventSource.CLOSED) {
      clearTimeout(silence);
      retry(listen);
    } else {
      watch(FIRST_BEAT);
    }
  };
};
