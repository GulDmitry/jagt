import { now } from "../core/clock.js";
import { sayTo } from "../core/api.js";
import { sending } from "./submit.js";
import { t } from "../core/i18n.js";
import { toast } from "./toast.js";

const reportLine = /** @type {HTMLFormElement} */ (
  document.getElementById("report-line")
);
const sayInput = /** @type {HTMLInputElement} */ (
  document.getElementById("say")
);
const working = /** @type {HTMLElement} */ (document.getElementById("said"));

const EVERY = 3000;
const GIVE_UP = 300000;

const state = {
  poll: 0,
};

export const stopWaiting = () => {
  working.hidden = true;
  if (state.poll) {
    clearInterval(state.poll);
  }
  state.poll = 0;
};

const giveUp = () => {
  stopWaiting();
  toast(t("report.silent"));
};

/** @param {() => void} repaint */
const waitForTheAnswer = (repaint) => {
  stopWaiting();
  working.hidden = false;
  const until = now() + GIVE_UP;
  state.poll = setInterval(() => {
    if (now() > until) {
      return giveUp();
    }
    return repaint();
  }, EVERY);
};

/**
 * The line typed at an open report goes to `about()`'s session, and the answer is followed with `repaint`.
 * @param {{ about: () => string | null, repaint: () => void }} handlers
 */
export const follow = ({ about, repaint }) => {
  reportLine.onsubmit = (event) => {
    event.preventDefault();
    const line = sayInput.value.trim();
    const task = about();
    if (!line || !task) {
      return;
    }
    sending(reportLine, {
      done: () => {
        sayInput.value = "";
        waitForTheAnswer(repaint);
      },
      send: () => sayTo(task, line),
      waiting: "",
    });
  };
};
