# 0385 — Every human hand-off is one explicit list

[← decisions](README.md) · rule: [`master`](../../openspec/specs/master/spec.md)
· supersedes [0214](0214-the-master-acts-by-default.md)
· on [0043](0043-act-stops-itself-after-three-bad-endings.md), [0140](0140-in-act-the-master-decides-a-stop-for-a-suspected-loop.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-28 by the owner's order of 2026-12-27, by the commit landing `roles.master.mine` as the one hand-off list.

## Context

- jagt runs a full cycle with no human; a wait on a human no key names is a task that waits forever, unseen.
- 0214 gave `mode` and `mine` defaults; the default list and the code's had drifted apart.
- `codeReview.repliesToPeopleUnasked` repeated `mine: [reply]`; the acceptance's second dispute was the human's in code alone.

## Decision

- **`roles.master.mode`, `roles.master.mine` and `tracker.mode` are required**: an unset one refuses the start.
- **`mine` is the one list of every step that waits on a human**, read by every role: the brief, the code reviewer, the jobs,
  the board's turns and a notification's `{who}`. New words: `approve`, `done`, `merge`, `accept`; `review` means the human passes code review.
- **Where no owner has a move, the task stops `UNOWNED` naming the right**, routed as `stopped-unowned`; a stop already standing is
  re-typed in place, never a second stop.
- **The act brake keeps its demotion to `judge`**, and its halt stops each open task `UNOWNED` until `act` restores it.
- **A start refuses a wait `mine` does not name**: `deploy.requireApproval` without `approve`, `usageLimits.wakeOnReset` off without `lift`.
- The server starter keeps `mine: [merge]`; the desktop starter keeps the plan gate, the deploy, the revert, `reply` and `merge`.

## Rejected

- Defaults for `mode` or `mine`: a default is a hand-off nobody wrote down.
- A second key per wait (`repliesToPeopleUnasked`): two keys for one question.

## Reopen when

- An `UNOWNED` stop fires on a step a human always takes in practice, so the list misses a word.
