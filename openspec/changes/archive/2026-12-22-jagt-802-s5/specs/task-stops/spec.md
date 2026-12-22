## MODIFIED Requirements

### Requirement: jagt stops a task it suspects it is looping
`TaskStops` SHALL stop a task, its status kept, on any trigger since the last `lift`: `loopBreaker.stalledRounds` (3) relayed rounds running with one
`RoundKey`; a Master ship past `loopBreaker.ships` (4) within `autoReview.windowHours` that answered a round with a new key; a failed verification, probe,
not-ready plan or round, or a review round, sent back past `loopBreaker.rounds` (3) running in 24h. Counts derive from the round log, none stored.
#### Scenario: Reworked plans are work
- **WHEN** ABC-42's plan is returned a fourth time and each of the three before answered a different plan
- **THEN** it is relayed and nothing stops
#### Scenario: Rounds that resolve nothing
- **WHEN** ABC-42 gets a fourth relayed round with the key of the three before: the same notes, head commit and `unit-tests` failing
- **THEN** nothing is relayed, the card asks `lift the stop`, and one notification names the rounds
- **AND** the key is the host's ids alone: open threads with newest notes, head commit, failing jobs; a model's wording never changes it, a key not read repeats nothing
#### Scenario: A new note resets the count
- **WHEN** ABC-42 shipped five times today, every round before a ship bringing a new key, and the Master would ship again
- **THEN** it ships, and nothing stops it
- **AND** a new thread, note or head commit restarts the `stalledRounds` count: two idle rounds, a note, two idle rounds count two
#### Scenario: Ships going round
- **WHEN** ABC-42 shipped four times today and no round before a ship brought a new key, and the Master would ship again
- **THEN** it presses nothing and the hover says `ships without a new note in 24h: 4`
- **AND** a ship answering no round counts only when pressed on the tree of the ship before
- **AND** nothing is pressed on the tree the last ship was pressed on, untracked paths included; a changed or unreadable one is due
- **AND** after three such ships, once !571 merged, a fourth is refused with no step recorded, so it never counts and nothing stops
#### Scenario: Ships of new work
- **WHEN** ABC-42 shipped four times today, each on a tree other than the ship before, and no round answered any of them
- **THEN** the Master ships again and nothing stops
#### Scenario: Red rounds running
- **WHEN** ABC-42's verification fails a fourth time with no other step sent between, or the Master returns it a fourth
- **THEN** nothing is sent, nobody is asked, it stops where it is, and the hover says `verify sent 3 rounds running in 24h`
