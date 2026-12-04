## MODIFIED Requirements

### Requirement: A silent session is woken before the human is told
A session holding its turn with no beat (a report, a working read or a lift) for `watchdog.staleAfter` SHALL show nothing new on the
card and ping nobody; `ReconcileJob`'s session turn row says the `silent` step to a running one once, hands the task to a fresh session
once, each given `watchdog.staleAfter`, then stops it as `SILENT`: a jagt stop (`GUARD`) ending on the session's report, the Master's first.
#### Scenario: The nudge and the relay bring nothing
- **WHEN** ABC-42's session ended its turn with no report and its process still runs
- **THEN** the card shows nothing new and jagt tells the session `silent` once `watchdog.staleAfter` passed
- **WHEN** `watchdog.staleAfter` passes with no report
- **THEN** jagt hands the task to a fresh session once, still showing nothing new
- **WHEN** `watchdog.staleAfter` passes again with no report
- **THEN** the task stops as `SILENT`: a jagt stop naming that its end is the session's report, never the problem colour
#### Scenario: The session answers
- **WHEN** the nudge or the fresh session reports
- **THEN** nothing is shown and no stop is set
#### Scenario: The human is typing in its window
- **WHEN** a draft sits unsent in ABC-42's window
- **THEN** nothing is typed over it
