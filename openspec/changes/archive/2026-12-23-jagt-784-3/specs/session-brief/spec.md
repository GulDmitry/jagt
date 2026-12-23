## MODIFIED Requirements

### Requirement: A session judges each switch that is on
A session SHALL answer each of `autoplan`, `visualize` and `diagnose` that is on as `yes — <why>` or `no — <why>`.
The answers go in `switches` (`protocol/plan/SwitchJudgements`) of its first `update_agent_status` report, whatever status it reports.
jagt SHALL refuse such a report as `validation`, naming the switch, when an answer is missing, lacks its why or is unknown.
Other reports need none; a later answer replaces an earlier. Kept answers show on the card's hover and Artifacts tab.
#### Scenario: A switch left unanswered, or off
- **WHEN** `visualize` is on and ABC-42's first report has no `switches` answer for it **THEN** it is refused as `validation` naming `visualize`; the task stays NEW
- **WHEN** `visualize` is off and the first report of ABC-42 carries no answer for it **THEN** the report is accepted
#### Scenario: A no with its why
- **WHEN** ABC-42 reports `switches: {"visualize": "no — config-only change"}` **THEN** its hover and Artifacts tab read `visualize: no — config-only change`
