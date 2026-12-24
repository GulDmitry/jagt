import { MOMENT, card, lift, ordinal, tools, verb } from "./cardKit.js";
import { when } from "../components/html.js";

const STOPS = [
  [
    "STALLED",
    "GUARD",
    "rounds bring nothing new",
    "Give the session what the rounds lacked; if nothing was missing, report a jagt defect",
  ],
  [
    "SHIPS",
    "GUARD",
    "ships with no new note",
    "Check a new note or commit waits to ship; if one does, report a jagt defect",
  ],
  [
    "MISS",
    "GUARD",
    "no case for this step",
    "Set off by jagt or the Master: report a jagt defect; by a session: add a case if one should send it",
  ],
  [
    "ROUNDS",
    "GUARD",
    "same round sent too often",
    "Answer the session's question, or give it what it lacked",
  ],
  [
    "PACE",
    "GUARD",
    "too many unattended moves in an hour",
    "Read the last hour's moves: say what each one changed",
  ],
  [
    "CHECKS",
    "BROKEN",
    "checks cannot be read",
    "Check that the code host's MCP can list the pipelines",
  ],
  [
    "SILENT",
    "GUARD",
    "session silent",
    "jagt nudged it and handed it to a fresh session; ask it where it stands",
  ],
  [
    "UNDELIVERED",
    "BROKEN",
    "a step never landed",
    "Check that the session's window is running",
  ],
  [
    "UNCHANGED_FAILURE",
    "GUARD",
    "same failure again",
    "Change the tree, or fix the check itself: its access, a file it needs, or a probe that execs into a stack no earlier probe starts",
  ],
  [
    "INFRA",
    "BROKEN",
    "checks failed on infrastructure",
    "Re-run the job or fix the runner: the next read of the checks clears it",
  ],
  [
    "WAIT",
    "BROKEN",
    "a dependency stayed down",
    "Bring up what the session named: its next report clears it",
  ],
  [
    "ACCEPTANCE_FAILED",
    "GUARD",
    "the acceptance check failed",
    "Fix what the check needs, then lift: the same check runs once more",
  ],
  [
    "BASE_RED",
    "GUARD",
    "the base is red",
    "Wait until the base compiles: the next green run of the verify command ends the stop",
  ],
  [
    "ACCEPTANCE_UNREAD",
    "BROKEN",
    "acceptance lacks an input",
    "Make the missing input readable: jagt's next read of it clears the stop",
  ],
  [
    "DEPLOY_UNREAD",
    "BROKEN",
    "deploy pipeline cannot be read",
    "Check that the code host's CLI can list the deploy commit's pipelines",
  ],
  [
    "USAGE_LIMIT",
    "GUARD",
    "usage limit reached",
    "The reset ends the stop; usageLimits.wakeOnReset in jagt.yml wakes the session then",
  ],
  [
    "FRESH_STARTS",
    "GUARD",
    "too many fresh sessions",
    "The task outgrew its sessions: split it, or raise agent.freshStartCap",
  ],
  [
    "PROTECTED_PATH",
    "GUARD",
    "a protected path changed",
    "Read the change to it: accept it, or send the session back to undo it",
  ],
  [
    "BUDGET",
    "GUARD",
    "task budget spent",
    "Raise usageLimits.perTask in jagt.yml and restart jagt: a lift under the same limit stops it again",
  ],
  [
    "DESIGN",
    "GUARD",
    "a design decision is open",
    "Decide the open design question, or send the session back with the answer",
  ],
  [
    "NOT_REPRODUCIBLE",
    "GUARD",
    "the bug does not reproduce",
    "Give the session steps that reproduce it, or close the task as not reproducible",
  ],
  [
    "MISSING_CHECK",
    "GUARD",
    "a required check is missing",
    "Add the check the project requires, or lift where it does not apply",
  ],
  ["PAUSE", "PAUSE", "you paused it", "Look at what you paused it for"],
];

const FIRST_ID = 200;

export const stopCards = STOPS.map(([trigger, kind, reason, next], at) => {
  const paused = kind === "PAUSE";
  return card(`${trigger} (${kind}): ${reason}`, {
    actions: [lift, verb("done", "Done", "flow"), ...tools],
    alias: `p${ordinal(at)}`,
    ask: when(
      paused,
      "you can lift the pause",
      ["lift the stop", reason].join(" — "),
    ),
    attention: when(paused, "OPTIONAL", "REQUIRED"),
    hint: when(
      paused,
      "you paused this task; lift your pause to let jagt move it again",
      "the task is stopped; hover for why and what to check, then lift or close",
    ),
    id: `ABC-${FIRST_ID + at}`,
    owner: "YOU",
    status: "IN_PROGRESS",
    statusLabel: when(paused, "‖ paused", "agent working"),
    stop: { at: MOMENT, evidence: reason, kind, next, reason },
    title: "Export the audit trail as CSV",
  });
});
