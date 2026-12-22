import { JobsTable } from "../components/JobsTable.js";
import { html } from "../components/html.js";
import { now } from "../core/clock.js";
import { render } from "preact";

/** @param {HTMLElement} holder @param {import("../components/jobfacts.js").Job[]} jobs */
export const paintJobs = (holder, jobs) =>
  render(html`<${JobsTable} jobs=${jobs} now=${now()} />`, holder);
