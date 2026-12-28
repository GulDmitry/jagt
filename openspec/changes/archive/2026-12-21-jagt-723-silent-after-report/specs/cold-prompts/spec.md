## MODIFIED Requirements

### Requirement: A silent session is woken before the human is told
A session holding its turn with no report, working read or lift for `watchdog.staleAfter` SHALL show nothing new and ping nobody.
`ReconcileJob`'s session turn row says `silent` to a running session once, then hands the task to a fresh one once, each given `watchdog.staleAfter`.
It then stops as `SILENT`: a jagt stop (`GUARD`) ending on the session's report, the Master's first.
A session whose turn ended after its own report, and one nudged that resumes and ends its turn silent again, take the same chain.
#### Scenario: The nudge and the relay bring nothing
- **WHEN** ABC-42's session ended its turn with no report and its process still runs
- **THEN** the card shows nothing new and jagt tells the session `silent` once `watchdog.staleAfter` passed
- **WHEN** `watchdog.staleAfter` passes with no report
- **THEN** jagt hands the task to a fresh session once, still showing nothing new
- **WHEN** `watchdog.staleAfter` passes again with no report
- **THEN** the task stops as `SILENT`: a jagt stop naming that its end is the session's report, never the problem colour
#### Scenario: The session was silent after its own report
- **WHEN** ABC-42's session reported, ended its turn and its process still runs
- **THEN** it is told `silent`, handed to a fresh session and stopped as `SILENT`, each after `watchdog.staleAfter`
#### Scenario: The session resumes and falls silent again
- **WHEN** a nudged session resumes and ends its turn with no report
- **THEN** the chain starts afresh from the `silent` line
#### Scenario: The session answers
- **WHEN** the nudge or the fresh session reports
- **THEN** nothing is shown and no stop is set
#### Scenario: The human is typing in its window
- **WHEN** a draft sits unsent in ABC-42's window
- **THEN** nothing is typed over it
