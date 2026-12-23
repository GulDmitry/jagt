## MODIFIED Requirements
### Requirement: Limits are read through the CLI's own login
A `usage` job SHALL read the subscription's windows and paid usage every `usageLimits.every` through
`port/agent/SubscriptionUsage`, one adapter per `orchestrator.agent.cli`. The stored login is read at each call and never
kept or refreshed. `usageLimits.enabled: false` reads, tells and shows nothing.
#### Scenario: An expired login
- **WHEN** the stored token has expired **THEN** the read is unreadable, its cause naming that running the CLI refreshes it
#### Scenario: A changed answer
- **WHEN** the endpoint answers a shape the adapter does not know **THEN** the read is unreadable, logged with its cause, never zero
#### Scenario: An API key
- **WHEN** the CLI is signed in without a subscription
- **THEN** the answer is no subscription, apart from unreadable
#### Scenario: Rate limited
- **WHEN** the endpoint answers 429
- **THEN** no call is sent until its `Retry-After` or 5 minutes, whichever is longer, has passed, logged as one WARN per cooldown

### Requirement: Stats shows the limits
`stats` SHALL open with the last read (`UsageStatsRenderer`): each window's use and reset, and paid usage spent of its
limit. It adds no board mark, card element or colour.
Its cost line gives the median and p90 cost of deployed tasks, each also as a share of the week (`CostLines`):
the weekly window's used % over the cost of the tasks finished in that window, times the cost.
#### Scenario: A failed read
- **WHEN** the last read failed **THEN** `stats` says `could not read` with its cause, never that no limit applies
#### Scenario: Nothing read yet
- **WHEN** no read has run **THEN** `stats` carries no limits section
#### Scenario: A deployed task's cost as a share of the week
- **WHEN** deployed tasks cost 10 and 30 USD and the weekly window is 40 % used after 200 USD of recorded spend
- **THEN** the cost line shows median 20 USD (4 % of a week) and p90 30 USD (6 % of a week)
#### Scenario: The window is unread
- **WHEN** the weekly window or its recorded spend is unread **THEN** the share reads unknown and the USD figures stay

### Requirement: jagt's own spend outlives a restart
Every metered call SHALL add to `usage-by-day.jsonl` beside `state.json`, one line per period and kind (`UsageLedger`):
a day for 90 days, then its month for 24 months, then its year, folded on every write so the file stays bounded.
Each line's `usage` holds `maxCallCostUsd`, the dearest single call of that line, folded with max where the sums fold
with +; a line written before it was kept reads as 0.
It adds no board mark.
#### Scenario: A day ages past ninety
- **WHEN** a call is written after a day turned 90 days old
- **THEN** that day's line folds into its month's
#### Scenario: A line jagt cannot parse
- **WHEN** a line no longer parses **THEN** it is written back as it was, never dropped
#### Scenario: Two calls of one kind in a day
- **WHEN** a call costing 0.30 and one costing 0.05 are metered the same day
- **THEN** the line sums them to 0.35 and its `maxCallCostUsd` is 0.30
#### Scenario: A line written before the maximum was kept
- **WHEN** a call is metered into a line without `maxCallCostUsd` **THEN** its `maxCallCostUsd` is that call's cost

### Requirement: A wake says one line, once
At its time a wake SHALL say one line through `WindowInput.nudgeTaskWindow` and nothing else. It is taken off the task
before it is sent, so a stop is woken at most once, across a restart. A report of the session working again SHALL
cancel it.
#### Scenario: The reset passes
- **WHEN** the reset time passes with a wake pending **THEN** one line is said to the session, and no later run says it again
#### Scenario: The human has an unsent draft
- **WHEN** the reset passes while the window holds an unsent draft
- **THEN** the wake stays pending and is retried on the next run, never typed onto the draft
#### Scenario: The session moves first
- **WHEN** the session or a human starts a turn before the reset **THEN** the wake is cancelled
#### Scenario: A restart between the stop and the reset
- **WHEN** jagt restarts with a wake pending **THEN** the wake is still due at the reset

### Requirement: A usage-limit stop is a typed report
A turn the CLI ends on an API error SHALL be reported by its own hook event, whatever the error. `hooks/<runtime>.properties`
SHALL declare it as `turn-failure`, a POST to `/api/agent/session/turn-failure`, and the error word meaning a usage limit as
`rate-limit-error`. The failure whose error equals `rate-limit-error` SHALL arm the wake. jagt SHALL never infer a limit
from what a window shows. The task stops as `USAGE_LIMIT`, its card naming the reset and the wake key.
#### Scenario: The CLI ends a turn on a rate limit
- **WHEN** the CLI fires its failure event with the rate-limit error
- **THEN** the session is recorded as a failed turn naming that error, and the wake is armed
#### Scenario: The CLI ends a turn on another error
- **WHEN** the CLI fires its failure event with an error other than `rate-limit-error`
- **THEN** the session is recorded as a failed turn naming that error, and no wake is armed
#### Scenario: A runtime declares no such event
- **WHEN** `hooks/<runtime>.properties` has no `turn-failure` **THEN** no hook is written for it
#### Scenario: The stop's card with the wake off
- **WHEN** ABC-42 stops on the limit with `usageLimits.wakeOnReset` off and the 5h window resets at 15:00 UTC
- **THEN** its hover names 15:00 UTC as what ends the stop and the key `usageLimits.wakeOnReset`
- **AND** with no reset read, or a full window with no reset time, the hover says the reset is unread

### Requirement: A finished task keeps what it cost
A `finished.jsonl` row SHALL hold `costUsd` at list price: the task's agent session plus jagt's own reads attributed to it
(`FinishedTask.of`). Where the session's spend was never read, `costUsd` is absent, never 0.
A row also holds `startRung` (rung index in `agent.tiers`, and its model) and `type`, each absent where unknown.
The `stats` report SHALL end with the median `costUsd` of finished tasks that reached DEPLOYED. It adds no board mark.
#### Scenario: A task whose session was read
- **WHEN** a task with 2.00 USD of session spend and 0.50 USD of own reads is retired **THEN** its row holds `costUsd` 2.50
#### Scenario: A task whose session was never read
- **WHEN** a task with own reads but no session spend is retired **THEN** its row holds no `costUsd`, never 0
#### Scenario: The median
- **WHEN** deployed tasks cost 1.00 and 4.00 and a third has none **THEN** the median is 2.50 over 2 of 3
- **WHEN** no deployed task has a `costUsd` **THEN** `stats` says the median is `unknown`
#### Scenario: A task started on a routed rung
- **WHEN** a `chore` task routed to rung two is retired **THEN** its row holds `startRung` index 1 with its model, and `type` `chore`

### Requirement: Headless reads stop after repeated provider failures
After `orchestrator.assistant.breakerFailures` (3) consecutive model-provider failures, jagt SHALL refuse every
headless read for `orchestrator.assistant.breakerCooldown` (5m), then let one probe through. A refused read SHALL fail
as `AssistantUnavailable` naming the last provider error, never queued, never as a missing item.
#### Scenario: The provider keeps failing
- **WHEN** three headless reads in a row end on `API Error: 529 Overloaded`
- **THEN** the next read is refused as unavailable naming `529 Overloaded`, and no process starts
- **AND** opening is logged with its cause
#### Scenario: The cool-down has passed
- **WHEN** the cool-down has passed and a read arrives
- **THEN** that read alone runs; its success closes the breaker, its failure refuses reads for another cool-down
- **AND** a second read arriving during the probe is refused
- **AND** probing, re-opening and closing are each logged with their cause
#### Scenario: What counts as a provider failure
- **WHEN** a run ends on a 5xx, an overloaded or a network error
- **THEN** it counts; a usage limit, a timeout, a spend ceiling or an unusable answer does not
- **AND** a usage limit leaves the session wake path untouched
