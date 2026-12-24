## MODIFIED Requirements

### Requirement: A cold prompt starts fresh
A session may stand idle for `orchestrator.agent.cacheLifetime` (default `1h`, `0` never). A prompt typed after that
SHALL be written under the brief in `task_context.md` and start a fresh session (`SessionRelay.relayUnderCold`).
Only then SHALL it be answered with one line, a hand-over: the message moved to a fresh session of the task, which is
working on it now, and the idle threshold.
#### Scenario: An idle session gets a prompt
- **WHEN** a prompt comes after the cache lifetime
- **THEN** a fresh session holds it, and the line shown says so, names the threshold and no failure
#### Scenario: jagt cannot relay
- **WHEN** the relay or the fresh start fails, or jagt is down
- **THEN** the prompt reaches the old session and a warning with its cause is logged
#### Scenario: The prompt passes
- **WHEN** the session was working, is within the cache lifetime, or no task owns it
- **THEN** the prompt passes
- **WHEN** it starts with `/` or holds a pasted image
- **THEN** it passes whatever the idle time

### Requirement: A fresh start carries what the old session knew
Beneath the instructions in `task_context.md`, a fresh start SHALL carry, gathered without a model: the last report or
open question, the commits and changed files since the base (40 lines each), and the old transcript's path.
A fresh start replacing a session with no transcript SHALL carry the report and the git facts, and no conversation
or transcript path.
#### Scenario: A session with no transcript
- **WHEN** a fresh start replaces a session with no transcript
- **THEN** `task_context.md` holds the last report and the commits and files since the base,
  and no conversation or transcript path
#### Scenario: A round replaces a session the human talked to
- **WHEN** a round's fresh start replaces a session whose transcript holds the human's last words
- **THEN** `task_context.md` holds the round's instructions first, then the human's last words

### Requirement: A fresh start waits for the human
A fresh start SHALL NOT close a window holding input the human typed and has not sent.
Nor SHALL it while the turn their own prompt opened is still open. The instructions stay on disk and the fresh start waits, logging
`fresh start waits`. It proceeds when neither holds on two consecutive reads, two seconds apart, the window is gone or the task is removed.
A read that fails keeps the wait and is read again.
#### Scenario: A round arrives while the human types
- **WHEN** a new round arrives while the window holds the human's unsent input
- **THEN** the fresh start waits until it is sent and the turn ends
#### Scenario: A round arrives during the human's exchange
- **WHEN** a new round arrives while the turn their prompt opened is open
- **THEN** the fresh start waits until that turn ends
#### Scenario: The window dies while the fresh start waits
- **WHEN** the window is gone or the task removed during the wait
- **THEN** the wait ends and a fresh session starts, or nothing where the task is gone
#### Scenario: A read that fails keeps the wait
- **WHEN** the window cannot be read while the fresh start waits, and the human is gone on the reads after
- **THEN** the wait stands through the failure and the fresh session starts

### Requirement: The human's own cold prompt never waits
A prompt the human types into a session cold past the lifetime SHALL start its fresh session at once: their unsent
input and the turn that prompt opened are no holds; an unanswered question of the old session is. The hand-over line
SHALL be shown only where a fresh session started, as `SessionRelay.relayUnderCold` reports.
#### Scenario: A human prompt starts a fresh session at once
- **WHEN** the human types a prompt into a session cold past the lifetime
- **THEN** a fresh session starts at once and the hand-over line is shown
#### Scenario: The fresh start does not happen
- **WHEN** the fresh start does not happen
- **THEN** the prompt reaches the old session, no hand-over line is shown and a warning with its cause is logged

### Requirement: A prompt to a session past its context limit starts fresh
Where the session's last call held more context than `orchestrator.agent.contextLimit` tokens (default `150000`, `0` never),
a prompt SHALL start a fresh session. It is written under the brief in `task_context.md`.
The hand-over line SHALL name the context threshold. A session whose context is unread SHALL keep the prompt.
The limit SHALL be judged on the log of the session that sent the prompt, never on the newest log of the worktree:
a fresh session is not judged by the one it replaced.
#### Scenario: A prompt to a session past the limit
- **WHEN** a prompt arrives for a session whose last call passed `agent.contextLimit`
- **THEN** a fresh session holds it, and the hand-over line names the context threshold
#### Scenario: A prompt to a session below the limit
- **WHEN** the last call's context is below `agent.contextLimit`
- **THEN** the prompt goes to the running session
#### Scenario: The limit is off
- **WHEN** `agent.contextLimit` is `0`
- **THEN** no prompt is relayed for context size
#### Scenario: The context is unread
- **WHEN** the session's context is unread
- **THEN** the prompt goes to the running session and nothing is relayed
#### Scenario: The fresh session's first prompt
- **WHEN** a relay started a fresh session for the context limit and that session's first prompt reaches the prompt gate
- **THEN** the prompt goes through, whatever the replaced session's log holds, and no second fresh session starts
