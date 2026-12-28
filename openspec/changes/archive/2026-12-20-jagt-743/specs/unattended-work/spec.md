## MODIFIED Requirements

### Requirement: The cadence is the whole policy
`AutoReviewCadence` SHALL be the whole policy: enabled, the interval ramp, `watch(task, now)` → `task/review/AutoReviewWatch` (the
next-poll stamp, window elapsed, off, or nothing). `AutoReviewScheduler.decide` SHALL translate the same watch.

#### Scenario: An open request nothing polls
- **WHEN** a request is open and nothing polls it
- **THEN** the card says `polling off` or `cannot time this`: `sweep` by hand
- **AND** a round a poll cannot read is retried, then one desktop ping names what stopped it
- **AND** its request is read again only when its fingerprint or notes change, or you `sweep`

## ADDED Requirements

### Requirement: A review read is bounded
A review read SHALL list at most 20 unanswered threads, oldest first, with the total of them on the request (`HeadlessClaudeCodeHostAssistant`).
The round brief SHALL say how many were left out; a later round brings them once these are answered.

#### Scenario: More threads than the cap
- **WHEN** a request holds 173 unanswered threads
- **THEN** the read lists the 20 oldest and says 173, and the brief names the 153 left out
