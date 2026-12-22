import { make, span } from "../../core/dom.js";
import { choice } from "../choice.js";
import { row } from "./card.js";
import { t } from "../../core/i18n.js";

const WAITING_SAMPLE = 2;

const yoursHead = () =>
  make("div", "group yours", "", span("group-head", `${t("list.yours")} 2`));

/** @param {string} className @param {string} text @param {string} [key] */
const verbButton = (className, text, key) => {
  const button = make("button", className, text);
  if (key) {
    button.dataset.key = key;
  }
  return button;
};

const failedLastRun = () =>
  make(
    "table",
    "jobs",
    "",
    make(
      "tbody",
      "",
      "",
      make(
        "tr",
        "",
        "",
        make("td", "last failed", t("jobs.ago", { when: "6m" })),
      ),
    ),
  );

/** @param {string} className @param {string} text */
const planChange = (className, text) =>
  make("div", "doc", "", span(className, text));

/** @param {string} className */
const toastEdge = (className) =>
  make(
    "div",
    className,
    t(
      ["sample.done", "sample.refused"][
        Number(Boolean(className.includes("error")))
      ],
    ),
  );

/** @param {string} className */
const rowVerb = (className) => make("button", className, "▸_");

const gearButton = () => {
  const button = /** @type {HTMLElement} */ (
    document.getElementById("gear")?.cloneNode(true)
  );
  button.removeAttribute("id");
  return button;
};

const checkedChoice = () =>
  choice(
    "legend-theme",
    ["auto", "dark"].map((value) => ({ label: t(`theme.${value}`), value })),
    "dark",
    () => null,
  );

/** @param {string} className @param {string} level @param {string} text */
const logEntry = (className, level, text) =>
  make(
    "div",
    "log-lines",
    "",
    make(
      "p",
      className,
      "",
      span("log-time", "09:41:07"),
      span("log-level", level),
      text,
    ),
  );

export const pageRows = () => [
  row("yours", yoursHead()),
  row("moved", span("row-title changed", "Login form loses focus")),
  row(
    "plan",
    planChange("changed", "Retry the upload twice"),
    planChange("removed", "Retry the upload once"),
  ),
  row("rowverb", rowVerb("row-verb primary"), rowVerb("row-verb")),
  row("verbkey", verbButton("", "Focus", "f"), verbButton("apart", "Done")),
  row("jobfailed", failedLastRun()),
  row("toast", toastEdge("toast"), toastEdge("toast error")),
  row("tabtitle", span(null, "(2) jagt")),
  row(
    "interruptions",
    span(
      "waiting",
      t("header.waiting", Object.fromEntries([["n", WAITING_SAMPLE]])),
    ),
  ),
  row(
    "headerstate",
    span("chip", t("auto-review-off")),
    span("chip bad", t("jobs-failed", { count: 16, failing: 1 })),
    span("chip", t("header.acting")),
    make("button", "chip log on", t("legend.role")),
  ),
  row("headerpaused", span("chip paused", t("board-stopped"))),
  row(
    "headerbroken",
    span("chip bad", t("start-interrupted")),
    span("chip bad", t("offline")),
    span("chip bad", t("assistant")),
    span("chip bad", "code host CLI not logged in"),
    span("chip bad", t("tasks-stuck")),
  ),
  row("links", make("button", "link", "edit"), make("a", "task-link", "alpha")),
  row("stale", span("stale", "board")),
  row("gear", gearButton(), checkedChoice()),
  row("logentry", logEntry("log-line", "INFO", t("sample.done"))),
  row("logfailure", logEntry("log-line danger", "ERROR", t("sample.refused"))),
];
