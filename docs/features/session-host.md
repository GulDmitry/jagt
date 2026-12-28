# Session host
[← Features](../features.md) · Each line names one thing the session host does and links to the requirement that defines it.

## Session host · [spec](../../openspec/specs/session-host/spec.md)
- **Sessions in tmux or herdr** — Each agent runs in a tmux window or a herdr tab (`orchestrator.multiplexer`), viewed in kitty
  or Ghostty (`orchestrator.terminal`), on the first rung of `orchestrator.agent.tiers` where the notes name none.
  [spec](../../openspec/specs/session-host/spec.md#requirement-the-session-host-is-chosen-by-a-key-tmux-the-default)
- **A herdr workspace per project** — Each project with a running task gets a herdr workspace showing only its tasks, live; the session's
  workspace keeps all. [spec](../../openspec/specs/session-host/spec.md#requirement-a-herdr-project-workspace-mirrors-its-tasks)
- **Task state in the herdr sidebar** — Each herdr task's status and whose move it is show in the sidebar beside its tab.
  [spec](../../openspec/specs/session-host/spec.md#requirement-a-herdr-tasks-state-reaches-the-sidebar)
