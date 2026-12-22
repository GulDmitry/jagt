import * as dialog from "./reportdialog.js";
import { follow, stopWaiting } from "./followup.js";
import { refusal, text } from "../core/api.js";
import { t } from "../core/i18n.js";
import { toast } from "./toast.js";

/** @typedef {{ path: string | null, about: string | null, body: string, extra: HTMLElement | null, log: boolean, rows?: import("../core/logline.js").Row[] }} Showing */

/** @type {{ showing: Showing, asked: number, reread: number }} */
const state = {
  asked: 0,
  reread: 0,
  showing: { about: null, body: "", extra: null, log: false, path: null },
};

const stamp = () => (state.asked += 1);

/** @param {string} title @param {string} said @param {Showing} showing */
const draw = (title, said, showing) => {
  state.showing = showing;
  stopWaiting();
  dialog.paint(title, said, showing);
};

/** @param {string} title @param {string} said @param {{ extra?: HTMLElement | null, rows?: Showing["rows"] }} [options] */
export const showReport = (title, said, { extra = null, rows } = {}) => {
  stamp();
  const log = Boolean(rows);
  draw(title, said, { about: null, body: said, extra, log, path: null, rows });
};

/** @param {string} path */
const readOrNull = async (path) => {
  try {
    return await text(path);
  } catch {
    return null;
  }
};

const openPath = () => {
  if (dialog.isOpen()) {
    return state.showing.path;
  }
  return null;
};

/** @param {string} said */
const redrawWith = (said) => {
  state.showing = { ...state.showing, body: said };
  dialog.redraw(said, state.showing.log);
  stopWaiting();
};

/** The board changed under an open report: read it again, and stop waiting once it says something new. */
export const repaintReport = async () => {
  const read = openPath();
  if (!read) {
    return;
  }
  state.showing.extra?.dispatchEvent(new Event("reread"));
  state.reread += 1;
  const mine = state.reread;
  const said = await readOrNull(read);
  if (
    said === null ||
    mine !== state.reread ||
    !dialog.isOpen() ||
    state.showing.path !== read ||
    said === state.showing.body
  ) {
    return;
  }
  redrawWith(said);
};

/** @param {unknown} error @param {number} mine */
const refused = (error, mine) => {
  if (mine !== state.asked) {
    return true;
  }
  toast(refusal(error), true);
  return false;
};

/** False when the report could not be read, the caller deciding what a failed read costs it. */
/** @param {string} title @param {string} path @param {{ extra?: HTMLElement | null, about?: string | null, log?: boolean }} [options] */
export const openReport = async (
  title,
  path,
  { extra = null, about = null, log = false } = {},
) => {
  const mine = stamp();
  try {
    const said = await text(path);
    if (mine === state.asked) {
      draw(title, said, { about, body: said, extra, log, path });
      // Whatever changed WHILE this was being read reached no open dialog, so it is read once more now.
      await repaintReport();
    }
    return true;
  } catch (error) {
    return refused(error, mine);
  }
};

follow({ about: () => state.showing.about, repaint: repaintReport });
dialog.onClose(stopWaiting);

const YES = "yes";

/** @param {string} label @param {string} value */
const answerButton = (label, value) =>
  Object.assign(document.createElement("button"), {
    textContent: label,
    value,
  });

/** @param {string} question */
const questionForm = (question) => {
  const foot = Object.assign(document.createElement("footer"), {
    className: "dialog-foot",
  });
  foot.append(
    answerButton(t("palette.run"), YES),
    answerButton(t("close"), "no"),
  );
  const form = document.createElement("form");
  form.method = "dialog";
  form.append(
    Object.assign(document.createElement("p"), { textContent: question }),
    foot,
  );
  return form;
};

/** @param {string} question */
export const confirmed = (question) =>
  new Promise((resolve) => {
    const modal = document.createElement("dialog");
    modal.append(questionForm(question));
    modal.addEventListener("close", () => {
      modal.remove();
      resolve(modal.returnValue === YES);
    });
    document.body.append(modal);
    modal.showModal();
  });
