## Why

A session asked scope questions before its plan, and the Master withheld them as plan approvals
because `roles.master.mine` keeps `plan`: no right named such a question.

## What Changes

- A right `scope` covers the question a session asks while its plan gate is closed and no plan waits.
- The Master withholds that question only where `mine` keeps `scope`; unset, it answers.
- A question at `PLAN_PENDING` stays a plan approval, kept by `plan` or `replan`.

## Capabilities

### Modified Capabilities

- `master`: a question before the plan is the human's only where `mine` keeps `scope`.
- `task-start`: a closed plan gate holds a plan approval, not every question.
