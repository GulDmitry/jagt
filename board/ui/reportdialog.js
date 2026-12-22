import * as store from "../core/store.js";
import { ReportBody } from "../components/Report.js";
import { html } from "../components/html.js";
import { render } from "preact";

/** @param {string} id */
const element = (id) =>
  /** @type {HTMLElement} */ (document.getElementById(id));

const report = /** @type {HTMLDialogElement} */ (
  document.getElementById("report")
);
const reportTitle = element("report-title");
const reportBody = element("report-body");
const reportScroll = element("report-scroll");
const reportSection = element("report-section");
const reportLine = element("report-line");
const sayInput = /** @type {HTMLInputElement} */ (
  document.getElementById("say")
);

export const isOpen = () => report.open;
/** @param {() => void} listener */
export const onClose = (listener) => report.addEventListener("close", listener);

/** @param {string} said @param {boolean} log @param {import("../core/logline.js").Row[] | undefined} [rows] */
const drawn = (said, log, rows) => {
  reportBody.classList.toggle("log", log);
  render(
    html`<${ReportBody}
      said=${said}
      rows=${rows}
      taskIds=${store.tasks().map((task) => task.id)}
      log=${log}
    />`,
    reportBody,
  );
};

/** @param {string} title @param {string} said @param {import("./dialogs.js").Showing} showing */
export const paint = (title, said, { extra, about, log, rows }) => {
  reportTitle.textContent = title;
  drawn(said, log, rows);
  reportSection.replaceChildren(
    ...[extra].filter((one) => one instanceof HTMLElement),
  );
  reportLine.hidden = !about;
  sayInput.value = "";
  if (!report.open) {
    report.showModal();
  }
  reportScroll.scrollTop = 0;
};

/** @param {string} said @param {boolean} log */
export const redraw = (said, log) => {
  const where = reportScroll.scrollTop;
  drawn(said, log);
  reportScroll.scrollTop = where;
};

/** @param {HTMLDialogElement} dialog */
const closeOnBackdrop = (dialog) => {
  let pressedBackdrop = false;
  dialog.addEventListener("mousedown", (event) => {
    pressedBackdrop = event.target === dialog;
  });
  dialog.addEventListener("click", (event) => {
    if (pressedBackdrop && event.target === dialog) {
      dialog.close();
    }
  });
};

/** @type {HTMLElement} */ (document.getElementById("close-report")).onclick =
  () => report.close();
closeOnBackdrop(report);
