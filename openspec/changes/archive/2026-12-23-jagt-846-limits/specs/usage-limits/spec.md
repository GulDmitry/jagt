## MODIFIED Requirements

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
