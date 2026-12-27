# Task flow
[← Features](../features.md) · Each line names one thing a task's life does and links to the requirement that defines it.

## Task flow · [spec](../../openspec/specs/task-flow/spec.md)
- **One table of statuses** — One table says which action is allowed in which status and where it leads.
  [spec](../../openspec/specs/task-flow/spec.md#requirement-one-table-owns-the-life-of-a-task)
- **Verify before hand-back** — jagt runs the project's check command and sends a red run back to the session.
  [spec](../../openspec/specs/task-flow/spec.md#requirement-a-hand-back-waits-at-verifying)
- **Deploy check** — A deploy is checked where it landed — by its session, or by an acceptance run when `roles.acceptance.enabled` (off).
  A green pipeline stands it, a red one is re-run once, then goes back to the session in the deploy worktree. Key: `codeHost`.
  [spec](../../openspec/specs/deploy-check/spec.md#requirement-every-deploy-is-checked-where-it-landed)
  · [role](../../openspec/specs/acceptance/spec.md)
  · [host](../../openspec/specs/deploy-check/spec.md#requirement-the-code-host-is-chosen)
- **Deploy on approval** — An approved request deploys itself once, the code host named as who acted. Key: `deploy.onApproval`, off by default.
  [spec](../../openspec/specs/deploy-on-approval/spec.md#requirement-an-approved-request-deploys-itself-when-deployonapproval-is-on)
- **Require approval** — Deploy is offered only on an approved request, never a reviewed one. Key: `deploy.requireApproval`, off by default.
  [spec](../../openspec/specs/deploy-on-approval/spec.md)
- **Withhold an action** — A human keeps `deploy` from one task: its verb, the Master and `deploy.onApproval` are all refused until released.
  [spec](../../openspec/specs/deploy-on-approval/spec.md#requirement-a-tasks-withheld-action-is-refused-on-every-path)
- **More checkers** — A folder `roles/<id>/role.yml` declaring `jobs: true` runs its own check at deploy beside acceptance.
  [spec](../../openspec/specs/acceptance/spec.md#requirement-a-checker-declares-its-jobs-and-its-read-steps)
- **Acceptance workspace** — Acceptance keeps scenarios in its own folder, laid out as `role.yml` maps it, writes only there,
  and asks one question per ticket gap in a session.
  [spec](../../openspec/specs/acceptance-workspace/spec.md#requirement-acceptance-keeps-its-checks-in-its-workspace)
  [spec](../../openspec/specs/acceptance-workspace/spec.md#requirement-acceptance-analyses-a-ticket-before-its-plan)
  [spec](../../openspec/specs/acceptance-workspace/spec.md#requirement-acceptance-has-an-interactive-session)
- **Workspace merge request** — Where the acceptance workspace is inside a project, jagt commits it on `jagt/acceptance-<role>` and opens or updates
  one request, never the base branch; off by default (`workspace.mergeRequest` in `roles/acceptance/role.yml`).
  [spec](../../openspec/specs/acceptance-workspace/spec.md#requirement-the-workspace-is-proposed-by-a-request-of-jagts-own)
- **Flows setup** — A `setup` command in the `flows` block of `roles/acceptance/role.yml` runs before the flows when its `lock` files changed.
  [spec](../../openspec/specs/acceptance-workspace/spec.md#requirement-a-flows-setup-runs-when-its-lock-files-change)
- **Stalled conflict** — A deploy conflict handed to its session that stops moving is yours: one banner, the card says why.
  [spec](../../openspec/specs/task-flow/spec.md#requirement-a-stalled-deploy-conflict-is-the-humans)
- **Starting a task** — A task starts from a ticket or a sentence, in its own worktree on its own branch.
  [spec](../../openspec/specs/task-start/spec.md#requirement-a-task-starts-on-its-own-branch-in-its-own-worktree)
- **Setup in a new worktree** — A project's `setupCommand` runs once in every new worktree before its session starts.
  A failure or `setupMinutes` ends the start, naming the project and the output's tail.
  [spec](../../openspec/specs/task-start/spec.md#requirement-a-projects-setup-command-runs-in-every-new-worktree)
- **Teardown before removal** — A project's `teardownCommand` runs in a task's worktree before jagt removes it.
  A failure or `setupMinutes` logs one WARN naming the project, the task and the cause, and the removal goes on.
  [spec](../../openspec/specs/platform/spec.md#requirement-a-teardown-command-runs-before-a-worktree-is-removed)
- **Install once** — A project's `installCommand` runs in its own checkout once per base commit; `installFolders` are cloned into each new worktree.
  A registry answering 401 or 403 marks the board's head and stops no start.
  [spec](../../openspec/specs/task-start/spec.md#requirement-a-projects-dependencies-install-once-and-reach-every-new-worktree)
- **Companion projects** — A project's `companions` join every task started on it, one worktree and one request each.
  [spec](../../openspec/specs/repo-attach/spec.md#requirement-a-projects-companions-join-every-task-started-on-it)
- **Plan first** — A task asked to plan, or under autoplan, changes no file but its plan until you approve the plan on the board.
  [spec](../../openspec/specs/task-start/spec.md#requirement-plan-first-is-a-gate-jagt-holds)
- **Judge before work** — A task a tracker or code host opens is judged by its session first; an unsound ticket stops for you.
  [spec](../../openspec/specs/task-start/spec.md#requirement-plan-first-is-a-gate-jagt-holds)
- **Plan before a project** — `plan first`, no project ticked: plans in a scratch folder; approval cuts each `[changed]` project's worktree.
  [spec](../../openspec/specs/task-start/spec.md#requirement-a-task-may-plan-before-it-has-a-repository)
- **One writer of a task** — a change of a stored task is a move the reducer applies and journals; a data file has two holders.
  [spec](../../openspec/specs/task-writes/spec.md)

## Reproduction · [spec](../../openspec/specs/session-brief/spec.md)
- **Reproduction** — A bug's plan shows how to reproduce it, by API calls or UI steps on a test environment.
  Key: `orchestrator.projects.<p>.reproduce`, off by default: the session then reports `reproduced` or `not_reproducible` before any code.
  The second stops the task until your lift.
  [spec](../../openspec/specs/session-brief/spec.md#requirement-a-bugs-plan-shows-how-to-reproduce-it)
