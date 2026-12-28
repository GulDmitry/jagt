## MODIFIED Requirements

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
- **WHEN** the session's context is unread, or its log failed to read
- **THEN** the prompt goes to the running session and nothing is relayed
#### Scenario: The fresh session's first prompt
- **WHEN** a relay started a fresh session for the context limit and that session's first prompt reaches the prompt gate
- **THEN** the prompt goes through, whatever the replaced session's log holds, and no second fresh session starts
