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
