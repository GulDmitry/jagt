import * as filters from "./filters.js";
import * as selection from "./selection.js";
import { byId, closest } from "../core/dom.js";
import { render } from "./render.js";

byId("report-body").addEventListener("click", (event) => {
  const id = closest(event, "a[data-task]")?.dataset.task;
  if (!id) {
    return;
  }
  event.preventDefault();
  /** @type {HTMLDialogElement} */ (byId("report")).close();
  filters.box.value = id;
  selection.choose(id);
  render();
});

const deepLink = new URLSearchParams(window.location.search).get("task");
if (deepLink) {
  filters.box.value = deepLink;
  selection.link(deepLink);
}
