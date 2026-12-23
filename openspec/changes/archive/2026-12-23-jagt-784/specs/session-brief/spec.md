## ADDED Requirements

### Requirement: A ticket reversing working behaviour is checked for intent first
A session SHALL check whether working behaviour a ticket reverses was deliberate: git history and blame, the earlier task, the spec, the decision.
#### Scenario: A bug ticket asking for the opposite of what was built
- **WHEN** ABC-42 asks to undo what an earlier task, spec or decision asked for **THEN** the session asks with `outcome=question` and codes nothing
- **WHEN** only the git history of the site suggests the behaviour was chosen **THEN** `plan.md` names that history for the human's review
- **WHEN** no earlier task, spec or decision stands behind the behaviour **THEN** the session goes on without a question

## MODIFIED Requirements

### Requirement: A session judges each switch that is on
A session SHALL answer each of `autoplan`, `visualize` and `diagnose` that is on as `yes — <why>` or `no — <why>`.
The answers go in `switches` (`protocol/plan/SwitchJudgements`) of its first `update_agent_status` report, whatever status it reports.
jagt SHALL refuse such a report as `validation`, naming the switch, when an answer is missing, lacks its why or is unknown.
Other reports need none; a later answer replaces an earlier. Kept answers show on the card's hover and Artifacts tab, as `visualize: no — <why>`.
#### Scenario: A switch left unanswered, or off
- **WHEN** `visualize` is on and the first report of ABC-42 carries no `switches` answer for it
- **THEN** the report is refused as `validation` naming `visualize`, and the task stays NEW
- **WHEN** `visualize` is off and the first report of ABC-42 carries no answer for it **THEN** the report is accepted
#### Scenario: A no with its why
- **WHEN** ABC-42 reports `switches: {"visualize": "no — config-only change"}` **THEN** its hover and Artifacts tab read `visualize: no — config-only change`

### Requirement: A plan hand-back answers its switches too
A session's answers SHALL go in the report handing back its plan at `PLAN_PENDING` too, judged after reading the task.
jagt SHALL refuse a plan hand-back answering `visualize` with `yes` as `validation` naming `task_visual.md`, while the file is missing.
jagt SHALL refuse it too while a `mermaid` fence of that file fails Mermaid's own parser (`diagramCheck`, default `mermaid`).
#### Scenario: A plan handed back without an answer
- **WHEN** ABC-42 hands back its plan with `visualize` on and no answer for it **THEN** it is refused as `validation` naming `visualize`; the task stays
#### Scenario: A yes without its picture
- **WHEN** ABC-42 hands back its plan answering `visualize` with `yes — <why>` and its worktree holds no `task_visual.md`
- **THEN** the report is refused as `validation` naming `task_visual.md`, and the task stays where it was
#### Scenario: A picture that does not parse
- **WHEN** ABC-42 hands back its plan answering `visualize` `yes — <why>` and a `mermaid` fence of its `task_visual.md` holds a `;` in a label
- **THEN** the report is refused as `validation` naming `task_visual.md`, the fence, its line and the parser's first error; the task stays
- **AND** with `diagramCheck` `none`, or a parser that cannot run, the report is accepted

## REMOVED Requirements

### Requirement: The switch answers are kept and shown
**Reason**: Folded into "A session judges each switch that is on", which holds the kept answers and their display.
**Migration**: None; the scenario moved with it.
