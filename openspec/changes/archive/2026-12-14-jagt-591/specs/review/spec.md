## MODIFIED Requirements

### Requirement: The outcome is a field
`update_agent_status` SHALL take `outcome` (`question` | `no_changes` | `progress`) and `reviewRequestUrl`, the brief ending
all three at REVIEW_PENDING. What a report means SHALL be the task's `task/turn/AgentReport`, never a marker read out of its
line; an outcome typed into the message is words. A `state.json` from before SHALL read it once from the line's marker.
Over uncommitted work `no_changes` SHALL become a round with a diff (`WorktreeChanges`, one `git status` per report).
#### Scenario: A marker typed into the message
- **WHEN** a session reports `outcome=question: which branch?` as its message and no `outcome` **THEN** the line reads as written, and nobody is asked
- **WHEN** jagt starts on a `state.json` whose line reads `awaiting: which database` **THEN** the card reads `NEEDS INPUT: which database`
#### Scenario: A round comes back clean or approved
- **WHEN** a round comes back clean, unapproved **THEN** REVIEWED, nothing asked of you
- **WHEN** an approval arrives **THEN** you are tapped, the one time: it is yours to deploy
- **WHEN** the agent says it changed nothing but files changed, or a commit its target lacks
- **THEN** not believed: the round has a diff, ship stays legal

## ADDED Requirements

### Requirement: A hand-back with nothing to ship is NO_CHANGES
A REVIEW_PENDING hand-back with no outcome, no repository holding work and no request open SHALL be NO_CHANGES, whatever the session said.
Ship is not legal.
#### Scenario: Nothing to ship
- **WHEN** ABC-42 is handed back with no outcome, no work held and no request open **THEN** NO_CHANGES: ship is illegal, the act is `close the task`
