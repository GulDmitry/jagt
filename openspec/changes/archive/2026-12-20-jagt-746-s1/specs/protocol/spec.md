## ADDED Requirements

### Requirement: A polled read caches as long as its cadence needs
A headless call SHALL run with the 5-minute cache TTL, except a polled kind whose configured cadence is over 5 and at most 60 minutes, which SHALL run with the 1-hour TTL. Today only the tracker intake poll is such a kind.
#### Scenario: Intake polls every 10 minutes
- **WHEN** `tracker.everyMinutes` is 10 and an intake call runs **THEN** it carries `ENABLE_PROMPT_CACHING_1H=1` and no `FORCE_PROMPT_CACHING_5M`
- **AND** an intake call at 3 minutes, or any other kind, keeps `FORCE_PROMPT_CACHING_5M=1`
