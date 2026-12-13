## MODIFIED Requirements

### Requirement: Stats shows the limits
`stats` SHALL open with the last read (`UsageStatsRenderer`): each window's use and reset, and paid usage spent of its
limit. It adds no board mark, card element or colour.
Its cost line gives the median and p90 cost of deployed tasks, each also as a share of the week (`CostLines`):
the weekly window's used % over the cost of the tasks finished in that window, times the cost.

#### Scenario: A failed read
- **WHEN** the last read failed
- **THEN** `stats` says `could not read` with its cause, never that no limit applies

#### Scenario: Nothing read yet
- **WHEN** no read has run **THEN** `stats` carries no limits section

#### Scenario: A deployed task's cost as a share of the week
- **WHEN** deployed tasks cost 10 and 30 USD and the weekly window is 40 % used after 200 USD of recorded spend
- **THEN** the cost line shows median 20 USD (4 % of a week) and p90 30 USD (6 % of a week)

#### Scenario: The window is unread
- **WHEN** the weekly window or its recorded spend is unread
- **THEN** the share reads unknown and the USD figures stay
