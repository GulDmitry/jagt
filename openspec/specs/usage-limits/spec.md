# usage-limits Specification

## Purpose
Holds what the agent CLI's subscription used, shown and told; read it before changing a limit read or a wake.

## Requirements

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

### Requirement: A limit is told once per period, never gated
The job SHALL send a `USAGE` banner (`job/usage/UsageAlerts`) once per window period and SHALL never refuse or slow a task.
#### Scenario: A window fills
- **WHEN** the weekly window reaches 96% with thresholds 80 and 95
- **THEN** one banner says `week window at 95%`, and no later poll before its reset, nor a restart, repeats it
#### Scenario: Money starts flowing
- **WHEN** a window covering every model (`5h`, `week`) reads 100% while paid usage is enabled
- **THEN** one banner says `paid usage started`, with what is spent of the limit, until that window resets
#### Scenario: Spend rises inside every window
- **WHEN** paid spend rises while every window covering every model reads below 100% **THEN** no `paid usage started` banner is sent
#### Scenario: A model window fills
- **WHEN** only a model-scoped window (`week-<model>`) reads 100% **THEN** no `paid usage started` banner is sent
#### Scenario: Paid usage nears its limit
- **WHEN** paid usage reaches a `paidThresholds` share of its monthly limit **THEN** one banner says so, until it reads below that share again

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

### Requirement: A stop on a full window arms one wake
With `usageLimits.wakeOnReset: true` (default false, and off when `usageLimits.enabled` is false), a usage-limit stop SHALL
read the limits once. Where every window at its limit has a known reset, it SHALL arm one wake at the latest such
reset (`SessionWakes`, on the task). Where any full window has no reset time, no wake SHALL be armed.
#### Scenario: The window is full
- **WHEN** a session stops on a limit while the 5h window reads 100% and resets at 15:00
- **THEN** a wake is armed for 15:00
#### Scenario: No window is full, or a full one has no reset time
- **WHEN** a session stops on a limit while every window reads below 100%, or any full window has no reset time
- **THEN** no wake is armed and the session shows as stopped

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

### Requirement: A headless run has a spend ceiling
Every headless run SHALL be held to `orchestrator.assistant.maxCostUsd`, 2.55 unless set, and to the turns `maxTurnsByKind`
gives its kind: 8 for REVIEW_SWEEP, none for the others. A run reaching either SHALL come back as a failure.
#### Scenario: A run under the ceiling
- **WHEN** a headless read costs less than `maxCostUsd` **THEN** it answers as before
#### Scenario: A run reaches the ceiling
- **WHEN** a headless read reaches `maxCostUsd` before it answers **THEN** it fails naming the spend ceiling, with no answer read
#### Scenario: A review sweep reaches its turn cap
- **WHEN** a REVIEW_SWEEP read takes more than 8 turns **THEN** the CLI stops it and it fails as any failed read does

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

### Requirement: The header says when the assistant is unavailable
While the headless breaker is open or probing, jagt's lost reach SHALL hold driver `assistant` on host `local`, saying
`assistant unavailable: ` and the provider's last error. It SHALL end when the breaker closes. No second mark exists.

#### Scenario: The breaker opens
- **WHEN** the breaker is open
- **THEN** the head's one reach mark shows `assistant unavailable: 529 Overloaded` and the tab icon is red
- **AND** it is not pressable

#### Scenario: The breaker closes
- **WHEN** a probe read succeeds **THEN** the mark is gone

### Requirement: A task has a spend ceiling
`orchestrator.usageLimits.perTask` SHALL hold `tokens`, `costUsd` and `wallClock`, each unset by default, an unset one never reached.
The reconcile job SHALL stop a task past one as `BUDGET`, its evidence naming what is spent and the limit.
Spent is the task's tokens and cost, its agent's sessions and jagt's own reads together; wall clock runs from its first recorded step.
The ceiling holds whatever `usageLimits.enabled` says.
#### Scenario: Tokens past the limit
- **WHEN** ABC-42 has spent 1200000 tokens and `perTask.tokens` is 1000000
- **THEN** it stops as `BUDGET` with evidence `tokens: 1200000 spent, limit 1000000`
#### Scenario: Cost past the limit
- **WHEN** ABC-42 has spent 5.10 USD and `perTask.costUsd` is 5
- **THEN** it stops as `BUDGET` with evidence `cost: 5.10 USD spent, limit 5.00 USD`
#### Scenario: Wall clock past the limit
- **WHEN** ABC-42's first step was 190 minutes ago and `perTask.wallClock` is 3h
- **THEN** it stops as `BUDGET` with evidence `wall clock: 190 min spent, limit 180 min`
#### Scenario: Under every limit, or no limit set
- **WHEN** ABC-42 has spent less than each limit set, or `perTask` is unset
- **THEN** nothing stops it
#### Scenario: Two limits past
- **WHEN** ABC-42 has passed `tokens` and `costUsd` together **THEN** the evidence names both
#### Scenario: A finished task
- **WHEN** ABC-43 is `DEPLOYED`, `REVERTED` or `DONE` and has passed a limit **THEN** nothing stops it
#### Scenario: A lift under the same limit
- **WHEN** the human lifts a `BUDGET` stop and the limit is still passed
- **THEN** the task stops again on the next tick; the human raises the limit and restarts jagt first
#### Scenario: Subscription reads off
- **WHEN** `usageLimits.enabled` is false and a limit is passed **THEN** the task stops as `BUDGET`

### Requirement: A banner whose levels cannot be kept faults the job
Where the levels a poll fired cannot be written to `usage-alerts`, the `usage` job SHALL end that run as faulted naming the cause.
The banners due are still sent.
#### Scenario: The alert record cannot be written
- **WHEN** the weekly window reaches 96% and `usage-alerts` cannot be written
- **THEN** one banner says `week window at 95%` and the run ends faulted with the cause of the write
