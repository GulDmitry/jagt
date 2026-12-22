## MODIFIED Requirements

### Requirement: The board installs and restarts it
`supervise` SHALL write the agent for the staged jar and load it; it SHALL refuse a jar that is not the staged one, and `none`.
`restart` SHALL restart the installed agent; before `supervise` it SHALL say so. Neither is the Master's. A rebuilt running jar SHALL be told
as "press `restart`" where a supervisor stands. A staged jar whose link points at a newer build SHALL be told as a newer build staged,
not a corrupt running jar. A link missing while its watched file is unchanged SHALL raise nothing.
#### Scenario: A rebuilt jar
- **WHEN** a build rewrote the running jar and `supervisor` is `launchd`
- **THEN** the banner names the `restart` verb, and pressing it starts the new staged jar
#### Scenario: No supervisor
- **WHEN** the human presses `restart` or `supervise` with `supervisor` `none`
- **THEN** it is refused naming the key
#### Scenario: A staged jar link moves to a newer build
- **WHEN** jagt runs from the staged link and a later `stageJar` points it at another file
- **THEN** no ERROR is logged and the restart banner says a newer build is staged
#### Scenario: A staged jar link is missing while stageJar swaps it
- **WHEN** jagt runs from the staged link, the link is gone and the file it resolved to at startup is unchanged
- **THEN** no ERROR is logged, no banner shows and the watch tries again next minute
#### Scenario: The running jar's own file is rewritten or removed
- **WHEN** the file the running jar resolves to is rewritten or removed
- **THEN** the corrupt ERROR and the restart banner follow as today
