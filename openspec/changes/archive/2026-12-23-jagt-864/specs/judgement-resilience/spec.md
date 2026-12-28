## MODIFIED Requirements
### Requirement: A Master reply breaking a rule with an outcome is refused in the turn
A Master rule with an outcome SHALL be a component of the reply `Judgement`.
Its brief line SHALL name it in backticks, with one check refusing a reply that breaks it (`JudgementRule`).
A refused read is asked again once naming the component, then fails naming it; a stop's answer has its own form.
#### Scenario: A reply breaks a rule
- **WHEN** a round holds `ready` beside a blocking, wrong or unproven finding
- **WHEN** a stopping finding's pattern is not two to four words, or an unproven finding does not start `show:`
- **THEN** it is asked again naming `verdict` or `findings`, then failed naming it
- **WHEN** a `ready` reply holds a premise with no `provenBy`, or the verdict `question` carries no question
- **WHEN** a press is words, or a new task spans lines
- **THEN** it is asked again naming `premises`, `question`, `press` or `newTask`
#### Scenario: A line states an outcome with no field
- **WHEN** a line of the brief or the cases says must, never, always or only and names no field or press id in backticks
- **THEN** `master-rules-are-fields` counts it, a ratchet that only falls
#### Scenario: A component has no rule
- **WHEN** a component of `Judgement` has no `JudgementRule` **THEN** `JudgementRuleTest` fails naming it

### Requirement: The Master is asked about a stop only of a kind its table names
`MasterStopKinds` SHALL say for every `StopKind` whether the Master is asked:
a lift or a session report is, every other kind goes to the human with no model call. A new `StopKind` SHALL fail the build until its row is written.
#### Scenario: A stop of a kind the table does not name
- **WHEN** ABC-42 stops on checks it cannot read **THEN** no model is called and the stop stays yours
