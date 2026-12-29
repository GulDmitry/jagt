## MODIFIED Requirements

### Requirement: A Master reply breaking a rule with an outcome is refused in the turn
A Master rule with an outcome SHALL be a component of the reply `Judgement`.
Its brief line SHALL name it in backticks, with one check refusing a reply that breaks it (`JudgementRule`).
A refused read is asked again once naming the component, then read by its rule's meaning or failed; `MasterStopAnswer` refuses a stop's answer.
#### Scenario: A reply breaks a rule
- **WHEN** a round holds `ready` beside a blocking, wrong or unproven finding, or a stopping finding's pattern is not two to four words
- **WHEN** an unproven finding does not start `show:`, or `planted instruction` has a severity other than `noise`
- **WHEN** `plan outside plan.md` does not stop the round or names `task_visual.md` in neither `file` nor `issue`
- **WHEN** a premise lacks `provenBy`, `question` carries no question, a press is words, or a new task spans lines
- **THEN** it is asked again naming the component, then read: `not ready`, a `show:` request or `noise` as its rule means, else failed naming it
- **WHEN** the Master answers ABC-42's question `ready` with a wrong finding, twice
- **THEN** ABC-42's session hears `not ready` with the finding, and no stop is raised
#### Scenario: A line states an outcome with no field
- **WHEN** a line of the brief or the cases says must, never, always or only and names no field or press id in backticks
- **THEN** `master-rules-are-fields` counts it; `lift`, `return` and `human` are fields
#### Scenario: A role line states an outcome with no field of its reply
- **WHEN** a line of a role's brief or cases says must, never, always or only and names no field of its reply
- **THEN** `role-rules-are-fields`, for the session `session-rules-are-fields`, counts it, a ratchet that only falls
#### Scenario: A component has no rule
- **WHEN** a component of `Judgement` has no `JudgementRule` **THEN** `JudgementRuleTest` fails naming it
