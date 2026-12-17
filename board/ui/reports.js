import * as menu from "./menu.js";
import * as store from "../core/store.js";
import { onJobsClick } from "./chips.js";
import { openReport } from "./dialogs.js";
import { parts } from "./parts.js";

/** @param {string} id */
const openVerb = (id) => {
  const verb = store.verbs().find((each) => each.id === id);
  let title = id;
  if (verb) {
    title = `${id} — ${verb.hint}`;
  }
  return openReport(title, `/api/commands/${id}`, {
    extra: parts[verb?.part ?? ""]?.section?.(),
  });
};

menu.onPick(openVerb);
onJobsClick(() => openVerb("jobs"));
