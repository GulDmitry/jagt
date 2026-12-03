## RENAMED Requirements
- FROM: `### Requirement: An approved or deployed task's owner`
- TO: `### Requirement: A reviewed, approved or deployed task has a fixed owner`
- FROM: `### Requirement: Attention tiers`
- TO: `### Requirement: Every status names its attention tier`
- FROM: `### Requirement: Three clocks, three questions`
- TO: `### Requirement: Three clocks answer three questions`
- FROM: `### Requirement: Reaching a session`
- TO: `### Requirement: Focus reaches a session's window`

## MODIFIED Requirements

### Requirement: Focus reaches a session's window
`focus <task>` SHALL select the agent's window and raise the viewer, or say why not. The agent MUST live in tmux: a closed viewer stops nothing;
after a backend restart the next call reaches the new process. Who may reach the board, which can deploy, is
[board-security](../board-security/spec.md#requirement-the-board-stays-on-loopback-or-behind-a-login).
A worktree is briefed once, at creation; one older than a brief change keeps the old wording.
#### Scenario: The viewer was closed, or a brief changed
- **WHEN** you press Focus on a closed viewer **THEN** another viewer opens
- **WHEN** a session uses old wording
- **THEN** answer in the window, or recreate the task
