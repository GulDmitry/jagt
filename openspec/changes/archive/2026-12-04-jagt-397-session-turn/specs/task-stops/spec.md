## MODIFIED Requirements

### Requirement: An untaken round is relayed again
The round brief SHALL ask the session to name `round <tag>` in its report's message. The tag is the head of the round's digest,
none where a fact the round turns on is unknown. A round SHALL stay untaken until a report names its tag or one of its note ids.
A newer round or a `lift` also ends it. A sweep reading an untaken round again SHALL relay it and add no round to the trail.
#### Scenario: A round relayed while the session was mid-turn
- **WHEN** ABC-42's round is relayed, the session reports the round before without naming it, and the next sweep reads the same round
- **THEN** the sweep relays it again, and the trail still holds one round
#### Scenario: The report names the round
- **WHEN** the session reports with `round <tag>` in its message
- **THEN** the round is answered, and the next sweep reading it says it is unchanged
#### Scenario: An untaken round past its ceiling
- **WHEN** ABC-42's round stays untaken past its session turn's ceiling, its session idle after the nudge
- **THEN** `ReconcileJob` starts a fresh session once, told to take `round <tag>`
- **AND** on a second silence the task stops as `SILENT`, its evidence naming the untaken round
