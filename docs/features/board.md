# Board tabs
[← Features](../features.md) · Each line names one thing the open task's tabs do and links to the requirement that defines it.

## Board workspace · [spec](../../openspec/specs/board-workspace/spec.md)
- **Live terminal** — The Session tab streams the session's terminal and takes typing from every browser; the window follows its size while open.
  [spec](../../openspec/specs/session-stream/spec.md)
- **Session, Artifacts, Code and Diff tabs** — Watch the session and answer it, read a task's plan and notes, its worktree and its diff.
  [spec](../../openspec/specs/board-workspace/spec.md#requirement-the-open-task-has-its-six-tabs) ·
  [diff](../../openspec/specs/board-diff/spec.md) · [verbs](../../openspec/specs/board-verbs/spec.md)
- **The shelf** — The `shelve` verb sets a task aside into the closed `shelf N` group at the list's end; the server keeps it, so every browser agrees.
  [spec](../../openspec/specs/board-workspace/spec.md#requirement-rows-keep-their-place)
- **Answer under the question** — A question gets the message line right under it, its options as chips; a chip fills the line, never sends.
  [spec](../../openspec/specs/board-workspace/spec.md#requirement-the-message-line-stands-under-a-question)
- **Run a shell line** — The Session tab runs a shell line behind the CLI's escape, in a warm or a cold session; a CLI with none offers no run.
  [spec](../../openspec/specs/board-verbs/spec.md#requirement-a-shell-line-is-typed-behind-the-clis-escape)
- **Plan changes since approval** — The Artifacts tab marks plan lines new or rewritten since your last approval, and strikes removed ones.
  [spec](../../openspec/specs/board/spec.md#requirement-a-plan-shows-what-changed-since-its-last-approval)
- **Role logs** — Every running model role has a chip in the head; pressing it shows its log in the pane, again hides it; no tmux window.
  [spec](../../openspec/specs/board/spec.md#requirement-every-enabled-model-roles-log-opens-in-the-boards-pane)
