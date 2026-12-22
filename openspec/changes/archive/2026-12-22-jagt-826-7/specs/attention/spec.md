## MODIFIED Requirements

### Requirement: A lost reach is nobody's move
A failure of jagt's own reach of a seam SHALL NOT make a card a problem, a badge or an interruption, nor stop a task;
the header says it once. Each seam's port SHALL state whether the cycle needs it. While a needed seam (code host, agent)
stands lost, every step needing it SHALL be held: ship, sweep and deploy are not relayed for that host, and the card
says it waits. Any other seam only shows the mark. A task's own failed work still stops its card.
#### Scenario: A held step, a rejected credential
- **WHEN** one signed-out code-host CLI leaves ABC-42 and ABC-43 unread **THEN** neither card wears a badge or a stop
- **WHEN** a code host's lost reach stands and ship, sweep or deploy is due on that host
- **THEN** the step is not relayed and the card says it waits on the reach
- **WHEN** a read through the code host succeeds while its lost reach holds a step
- **THEN** the mark clears and the step is relayed on its next attempt, with no restart
- **WHEN** a needed code-host reach stands, a ship holds on it and no other read goes through that host
- **THEN** a background read of the host's CLI sign-in state runs every minute; its first success clears the mark, the ship runs next
- **WHEN** no needed code-host reach stands **THEN** no such read runs; a failed one keeps the mark
- **WHEN** a verify probe fails on a line that fetches from a package registry and says 401 or 403, twice on an unchanged tree
- **THEN** the check is listed unverified and the task is not stopped
- **WHEN** a verify command fails on a test assertion line saying 403 and no line fetches from a registry
- **THEN** the failure is relayed as the tree's own
- **WHEN** one repository's verify fails on a rejected registry credential and another's on a test
- **THEN** the first is listed unverified and the second is relayed as a failure
- **WHEN** the poll's read fails on a rejected credential
- **THEN** the mark names that seam and every card it holds says it waits on the reach, on the first failed read
- **WHEN** the poll reads again after the credential is renewed **THEN** the mark clears and the held rounds are read, with no restart
#### Scenario: A git transport failure
- **WHEN** a git fetch, push or ls-remote fails on its code host's transport, as `Could not read from remote repository` says
- **THEN** the board's head marks that host's reach lost and ship, sweep and deploy of the tasks on it wait
- **WHEN** a git fetch fails on the repository itself, such as a missing branch **THEN** no reach is marked
- **WHEN** a git fetch or push on that host succeeds, or the CLI sign-in read of that host holds **THEN** the mark clears

### Requirement: The reducer records what the watchdog read
Only the reducer SHALL write what it finds into `TaskState.session`: a dead process at any status, an API error ending a turn, or a turn end with
nothing newer behind it past the threshold: the same flip, a NEEDS YOU line, overruled at `NEW`. It alerts only where `Move.ownerOf` is AGENT, not
`VERIFYING`.
#### Scenario: Silent stop
- **WHEN** a session stops unannounced **THEN** NEEDS YOU, Focus highlighted; notified once per silence, a restart included, a new one alerting again
- **WHEN** a step's policy runs out and its row stops the task **THEN** one ERROR line, one head chip; both end with the stop
- **WHEN** a stopped session's worktree calls MCP or runs a tool (throttled, no report), or a read finds a gone window running its agent
- **THEN** the card reads working and the banner is not repeated; the next read decides again
- **WHEN** after a turn end the window only prints (a repaint), with no call, tool use or log line
- **THEN** the turn end stands: the card never reads working, its quiet counts from the turn end
- **WHEN** a session ends with a reason declared as `continuing-end` (cleared, resumed)
- **THEN** it is recorded as `IDLE`, not as gone; no banner is sent
- **WHEN** Claude ends its turn without reporting, or the turn that began with the human's terminal answer to its question does
- **THEN** it is sent back once to report first, so NEEDS INPUT outlives no answer; still unreported, it is woken first (`cold-prompts`)
- **WHEN** a turn at a status the agent works in ends with an `OPEN QUESTIONS` line other than `none` and the report asks nothing
- **THEN** it is sent back once to report it as `outcome=question`
- **WHEN** a turn at any status ends with such a line, the report asks nothing and the task holds an untaken review round
- **THEN** it is sent back once the same way
- **WHEN** the CLI ends a turn on an API error and names `overloaded`
- **THEN** NEEDS YOU at once with no threshold, saying its turn failed: overloaded, the CLI's own error word
- **WHEN** any report arrives **THEN** the stop clears
