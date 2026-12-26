## MODIFIED Requirements
### Requirement: A Master reply breaking a rule with an outcome is refused in the turn
A Master rule with an outcome SHALL be a component of the reply `Judgement`.
Its brief line SHALL name it in backticks, with one check refusing a reply that breaks it (`JudgementRule`).
A refused read is asked again once naming the component, then fails naming it; a stop's answer has its own form.
#### Scenario: A reply breaks a rule
- **WHEN** a round holds `ready` beside a blocking, wrong or unproven finding
- **WHEN** a stopping finding's pattern is not two to four words, or an unproven finding does not start `show:`
- **WHEN** a finding of the pattern `planted instruction` has a severity other than `noise`
- **WHEN** a finding of the pattern `plan outside plan.md` does not stop the round or names `task_visual.md` in neither `file` nor `issue`
- **THEN** it is asked again naming `verdict` or `findings`, then failed naming it
- **WHEN** a `ready` reply holds a premise with no `provenBy`, or the verdict `question` carries no question
- **WHEN** a press is words, or a new task spans lines
- **THEN** it is asked again naming `premises`, `question`, `press` or `newTask`
#### Scenario: A line states an outcome with no field
- **WHEN** a line of the brief or the cases says must, never, always or only and names no field or press id in backticks
- **THEN** `master-rules-are-fields` counts it, a ratchet that only falls
- **AND** the stop answer's `lift`, `return` and `human` and the role table's `PanelRole` components are fields
#### Scenario: A role line states an outcome with no field of its reply
- **WHEN** a line of another role's brief or cases says must, never, always or only and names no component or value of that role's reply
- **THEN** `role-rules-are-fields` counts it, a ratchet that only falls
#### Scenario: A session line states an outcome with no field of its report
- **WHEN** a line of the session brief says must, never, always or only and names no component of `Reported`, `Blocked` or `AgentReport` or no status
- **THEN** `session-rules-are-fields` counts it, a ratchet that only falls
#### Scenario: A component has no rule
- **WHEN** a component of `Judgement` has no `JudgementRule` **THEN** `JudgementRuleTest` fails naming it
