# 0314 — A Master rule with an outcome is a typed reply field, and the Master is asked less

[← decisions](README.md) · rule: [`master`](../../openspec/specs/master/spec.md) ·
on [0006](0006-the-machine-owns-every-move-a-model-only-judges.md), [0214](0214-the-master-acts-by-default.md),
[0285](0285-a-guarantee-has-one-gate.md), [0291](0291-every-fact-the-chart-reads-is-a-typed-observation.md)

## Status

Accepted 2026-12-23. Proposal 7 of the whole-project review (JAGT-850), register P4 and P8.

## Context

- 30 days to 2026-12-22: `service/master` 26 fixes in 11 defect families (`MasterPrompts` 8, `MasterPanel` 5),
  `job/verdict` 14 in 6; about 30 fixes changed a prompt or a brief.
- The Master's brief has 136 lines; 32 carry `must`, `never`, `always` or `only`. A rule held by prose alone is
  skipped by a model, then fixed by more prose.
- A Master round costs about 1M cached tokens; a finding only the Master made cost 21M.
- The Master earned its plan review (33 findings) and its answers (71 questions closed). In stop triage it handed 8
  of 10 stops back.

## Decision

- **A rule of the brief or the cases with an outcome is a component of the Master's typed reply**: an enum, an id or
  a boolean of `RoundReviewer.Judgement`, generated into the reply's schema.
  - Each such field has one machine check; a reply failing it is refused in the turn, as 0291 refuses a reply.
  - The brief's line names its field in backticks. A line with no field is advice and decides nothing.
- **The Master is asked only where it adds what no check does**: the plan, the round and a question.
  - A stop reaches it only for a stop kind the table `MasterStopKinds` names; any other goes to the human with no
    model call. The table is total over `StopKind` (0313).
  - A new duty of the Master starts as a row of that table or a field, never as a paragraph.
- **Hard check**, four parts:
  - row `master-rules-are-fields` (`MasterRulesFitness`): a line of `roles/master/brief.md.dist` or a row of
    `cases.md.dist` carrying an outcome word and no existing field or press id; a ratchet at today's count, to 0.
  - rows `role-rules-are-fields` (`RoleRulesFitness`, the acceptance, code-reviewer, triage and refine briefs) and
    `session-rules-are-fields` (`SessionRulesFitness`): the same against their own reply types; ratchets, to 0, because
    their rules mostly govern work, not a reply field.
  - test `JudgementRuleTest` (`JudgementRule`): each component of the reply has a check refusing a reply breaking it.
  - the total `switch` of `MasterStopKinds`: a new `StopKind` fails the build until its row says asked or not.
- The hand-back review's arm is the pilot's to choose (register P8); this record sets no model for it.
- Cost: about 8 fields and checks, one table; the brief shrinks; one day in four steps.

## Rejected

- More prose and an eval case per miss: an eval samples a model's obedience, a field removes the need for it.
- A second model checking the first: twice the spend for a rule a predicate holds.
- Dropping the Master: its plan review and its answers pay.

## Reopen when

- A fix lands for a Master rule that has a field, or the Master hands back more than half of a kind the table names.
