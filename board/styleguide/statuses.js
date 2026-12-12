import { card, ordinal, tools, verb } from "./cardKit.js";
import { when } from "../components/html.js";

const STATUSES = [
  ["NEW", "starting", "AGENT", ""],
  ["PLAN_PENDING", "plan waiting", "YOU", "read the plan"],
  ["IN_PROGRESS", "agent working", "AGENT", ""],
  ["VERIFYING", "verifying", "AGENT", ""],
  ["REVIEW_PENDING", "not shipped", "YOU", "review and ship"],
  ["SHIPPING", "pushing", "AGENT", ""],
  ["CI_POLLING", "out for review", "CI", ""],
  ["CI_FAILED", "checks failed", "YOU", "relay the failed checks"],
  ["REVIEWED", "awaiting approval", "CI", ""],
  ["APPROVED", "approved", "YOU", "you can deploy it"],
  ["DEPLOY_CONFLICT", "deploy conflict", "YOU", "resolve the conflict"],
  ["DEPLOYED", "deployed", "NONE", ""],
  ["REVERTED", "reverted", "YOU", "you can ship a fix"],
  ["DONE", "done", "NONE", ""],
];

const FIRST_ID = 100;

export const statusCards = STATUSES.map(([status, label, owner, ask], at) =>
  card(`${status}: ${label}`, {
    actions: [verb("done", "Done", "flow"), ...tools],
    alias: `s${ordinal(at)}`,
    ask,
    attention: when(
      ask.startsWith("you can "),
      "OPTIONAL",
      when(ask, "REQUIRED", "NONE"),
    ),
    hint: ask,
    id: `ABC-${FIRST_ID + at}`,
    owner,
    status,
    statusLabel: label,
    title: `A task ${label}`,
  }),
);
