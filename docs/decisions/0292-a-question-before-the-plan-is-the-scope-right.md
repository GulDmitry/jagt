# 0292 — A question before the plan is the `scope` right

[← decisions](README.md) · rule: [`master`](../../openspec/specs/master/spec.md) · [`task-start`](../../openspec/specs/task-start/spec.md)

## Status

Accepted 2026-12-22. Amends [0245](0245-the-first-plan-and-a-later-plan-are-two-rights.md);
on [0062](0062-a-permission-is-the-humans-to-grant.md), [0214](0214-the-master-acts-by-default.md).

## Context

- `MasterAnswerJob` withheld every question while the plan gate was closed and the Master did not hold `plan`.
- Unset `mine` keeps `plan`, so a mid-work question about open points of the ticket waited on the human (21 h in one case).
- No right named such a question; a model reading its words to tell it from an approval breaks 0062.

## Decision

- `MasterRight.SCOPE`: answering what the ticket leaves open while the plan gate is closed.
- The signal is the task's status, typed: a question at `PLAN_PENDING` is a plan approval (`plan` or `replan`);
  at any other status it is a scope question.
- Unset `mine` is `[scope, plan, replan, deploy, revert]`: the human keeps a question before the plan by default (0245's default plus `scope`).
- Omitting `scope` from `mine` hands such a question to the Master, which answers it as it answers any other.
- A plan opened in `plan` mode stays the human's whatever `mine` holds; that rule concerns approval and is unchanged.

## Rejected

- Leaving `scope` out of the unset `mine`: the Master would answer an unsound ticket's question by default, which the human keeps today.
- A model-judged "asks for approval" test: no typed signal, against 0062.

## Reopen when

- A session asks for a plan approval outside `PLAN_PENDING` and the Master answers it.
