# 0373 — A deploy verdict is one pure function of the pipelines holding its commit

[← decisions](README.md) · spec: [`deploy-check`](../../openspec/specs/deploy-check/spec.md#requirement-a-later-green-pipeline-ends-a-red-deploy) · on
[0360](0360-a-deploys-verdict-is-derived-over-every-pipeline-holding-its-commit.md),
[0109](0109-a-deploys-outcome-is-the-pipeline-jagt-reads-on-its-commit.md),
[0260](0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-26 for register row P6, awaiting the owner's acceptance.

## Context

- 0360 gave `DeployHoldings` the one read of the pipelines holding a commit, but how reads combine lived in two branches of it.
- Six fixes since the register each met one pipeline's read where several hold the commit.

## Decision

- **`DeployVerdict.over(pipelines)` is a pure function**, the pipelines oldest first: a red one a later green holds is not required;
  of the rest red outranks unreadable, unreadable outranks pending, and green stands only when every one is green.
- **`DeployHoldings` alone calls it**, for the verdict `DeployPipelines` stands on and for the conflict-ending read.
- **Hard check**: row `deploy-verdict-one-function` counts a mention of `DeployVerdict` outside `DeployHoldings`, max 0.
  `DeployVerdictProperties` pins the function over generated pipeline sets, `DeployVerdictTest` each shape.
- **The reconcile deploy step is `DeployCheckJob`'s read**: the reconciler only stores the facts that read records (`DeployStep.RedRead`, `Retried`).

## Not caught

- The six mapped fixes are logic faults in single seams; the function closes the class "two reads decide one verdict", not them.

## Rejected

- Reading every later pipeline for every own state: a running own pipeline ends on its own, and the host is called each minute.
- Red wins over a later green: the spec and 0360 let a later green stand for a red own pipeline.

## Reopen when

- A fix lands for a verdict that two pipelines of one commit decided differently.
