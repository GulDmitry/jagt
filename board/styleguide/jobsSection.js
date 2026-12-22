import { JobsTable } from "../components/JobsTable.js";
import { MOMENT } from "./cardKit.js";
import { ProjectChecks } from "../components/ProjectChecks.js";
import { State } from "./State.js";
import { html } from "../components/html.js";

const SIX_MINUTES = 360000;
const SOON = 14000;
const NINE_MINUTES = 540000;
const TEN_MINUTES = 600000;
const FIFTY_MINUTES = 3000000;

export const jobsSection = html`<section aria-label="Jobs">
  <h2>Jobs</h2>
  <main><${State} name="one failed, one never run, one running, one whose last run passed"><div class="jobs-table"><${JobsTable} now=${MOMENT} jobs=${[
    {
      describe: "runs the project’s verify command",
      id: "verify",
      lastError: "exit 1: 2 tests fail",
      lastStartedAt: MOMENT - SIX_MINUTES,
      nextRunAt: MOMENT + SOON,
      running: false,
      serves: "your tasks",
    },
    {
      describe: "starts a task on every item marked ready",
      id: "intake",
      lastError: null,
      lastStartedAt: null,
      nextRunAt: MOMENT + NINE_MINUTES,
      running: false,
      serves: "the tracker",
    },
    {
      describe: "reads the subscription’s limits",
      id: "usage",
      lastError: null,
      lastStartedAt: MOMENT,
      nextRunAt: null,
      running: true,
      serves: "housekeeping",
    },
    {
      describe: "removes the worktrees of closed tasks",
      id: "cleanup",
      lastError: null,
      lastStartedAt: MOMENT - TEN_MINUTES,
      nextRunAt: MOMENT + FIFTY_MINUTES,
      running: false,
      serves: "housekeeping",
    },
  ]}/></div></${State}></main>
</section>`;

export const checksSection = html`<section aria-label="Project checks">
  <h2>Project checks</h2>
  <main><${State} name="a repository ready to add"><ul class="checks-list"><${ProjectChecks} lines=${[
    { ok: true, text: "a git repository, origin git@host:g/billing.git" },
    { ok: true, text: "tasks are cut from origin/main" },
    { ok: false, text: "the key billing is taken: pick another" },
  ]}/></ul></${State}></main>
</section>`;
