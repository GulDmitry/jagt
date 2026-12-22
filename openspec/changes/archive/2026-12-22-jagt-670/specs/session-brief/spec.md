## MODIFIED Requirements

### Requirement: A plan hand-back answers its switches too
A session's answers SHALL go in the report handing back its plan at `PLAN_PENDING` too, judged after reading the task.
jagt SHALL refuse a plan hand-back answering `visualize` with `yes` as `validation` naming `task_visual.md`, while the file is missing.
jagt SHALL refuse it too while a `mermaid` fence of that file fails Mermaid's own parser (`diagramCheck`, default `mermaid`).
#### Scenario: A plan handed back without an answer
- **WHEN** ABC-42 hands back its plan with `visualize` on and no `switches` answer for it
- **THEN** the report is refused as `validation` naming `visualize`, and the task stays where it was
#### Scenario: A yes without its picture
- **WHEN** ABC-42 hands back its plan answering `visualize` with `yes — <why>` and its worktree holds no `task_visual.md`
- **THEN** the report is refused as `validation` naming `task_visual.md`, and the task stays where it was
#### Scenario: A picture that does not parse
- **WHEN** ABC-42 hands back its plan answering `visualize` with `yes — <why>` and a `mermaid` fence of its `task_visual.md` holds a `;` inside a message label
- **THEN** the report is refused as `validation` naming `task_visual.md`, the fence, its line and the parser's first error line, and the task stays where it was
- **AND** with `diagramCheck` `none`, or a parser that cannot run, the report is accepted
