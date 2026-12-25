# 0360 — A deploy's verdict is derived over every pipeline holding its commit

[← decisions](README.md) · rule: [`deploy-check`](../../openspec/specs/deploy-check/spec.md#requirement-a-later-green-pipeline-ends-a-red-deploy) ·
on [0109](0109-a-deploys-outcome-is-the-pipeline-jagt-reads-on-its-commit.md), [0133](0133-a-red-deploy-pipeline-is-rerun-once.md),
[0260](0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-25 for register row P6, awaiting the owner's acceptance.

## Context

- A deploy commit is held by more than one pipeline: its own, and every later one on the deploy branch that contains it.
- The verdict came from two reads in two classes: `DeployPipelines` read the pipeline on the commit; `DeployRedHandling` read a later
  green one, and only after the red's cause was judged.
- A red on infrastructure was judged and retried first, so a red a later green had superseded cost retries and could stop the task as `INFRA`.
- The class: a tick decides from one commit's read, and the conflict read decides from another.

## Decision

- **`DeployHoldings` alone reads the pipelines holding a deploy commit**: the pipeline on it, and the newest finished one on the deploy
  branch containing it. It answers the one pipeline that stands for the commit.
- **A later green stands for a red own pipeline**, on the code or on infrastructure, before the cause is judged and before any re-run
  or retry. A running, unknown or absent own pipeline waits as before: no later pipeline is read.
- **The conflict-ending read takes the same reader**: `DeployPipelines.redConflictDisproved` asks `DeployHoldings.disproved`.
- **Hard check**: row `deploy-pipelines-one-reader` counts a call of `onCommit` or `onBranchSince` in main code of `core`, `usecase`
  and `surface` outside `DeployHoldings`, max 0.
- The reconcile deploy step keeps deciding re-runs from the verdict facts the tick records (`DeployStep.RedRead`, `Retried`).

## Not caught

- Of the six fixes mapped to P6, the row catches none: they are a driver reading no infrastructure exit, a trace read as code, a beat counting
  red reads, an offer guard, a session leaving early and a restart pressing again. Each is a logic fault in its own seam.
- The row closes the class "two reads decide one deploy verdict", which the later-green fixes (c8c679395, f3ff5d2db, 0594d9ef9) met by case.

## Rejected

- Moving the pipeline read into the reconcile effect: `DeployCheckJob` reads every minute, the reconciler only when a step stalls.
- Reading the later pipeline for every non-green own state: a running pipeline costs a host call a minute and ends on its own.

## Reopen when

- A fix lands for a deploy verdict read from one pipeline while another holding the commit says otherwise.
