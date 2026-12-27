## ADDED Requirements

### Requirement: A banner whose levels cannot be kept faults the job
Where the levels a poll fired cannot be written to `usage-alerts`, the `usage` job SHALL end that run as faulted naming the cause.
The banners due are still sent.
#### Scenario: The alert record cannot be written
- **WHEN** the weekly window reaches 96% and `usage-alerts` cannot be written
- **THEN** one banner says `week window at 95%` and the run ends faulted with the cause of the write
