## MODIFIED Requirements

### Requirement: The badge's hover says when the cache goes cold
Where the move is the human's, `TaskView.coldAt` SHALL be the session's last sign (`Session.idleSince`) plus the cache lifetime.
The badge's hover SHALL say from it how long the session stays warm, or that an answer starts a fresh session; the board computes
the line when it renders, with no timer. `coldAt` is `0` where the runtime's cache never expires (`AgentTranscript.cacheExpires`),
the session signed nothing or the move is not the human's. The hover then has no such line.
#### Scenario: A question waits while the session is warm
- **WHEN** ABC-42 waits on the human and its session idled 40m of a 1h cache lifetime
- **THEN** the badge's hover says the session stays warm 20m more
#### Scenario: A question waits after the cache went cold
- **WHEN** ABC-42 waits on the human and its session idled past the cache lifetime
- **THEN** the badge's hover says an answer starts a fresh session
#### Scenario: No cache line without a human move or a lifetime
- **WHEN** `cacheLifetime` is `0`, its runtime's cache never expires, or ABC-42's move is not the human's
- **THEN** the badge's hover has no cache line
