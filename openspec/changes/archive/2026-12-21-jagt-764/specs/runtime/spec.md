## MODIFIED Requirements

### Requirement: A fresh start reads the notes
A fresh start SHALL read `task_notes.md`, rewritten every hand-back and capped (`TaskNotes`). It SHALL run the CLI, model and effort of the
session's rung of `agent.tiers`, except that a `next-model: <name>` line of the notes names the model. A name outside the allowed models SHALL
refuse the hand-back as `validation`. The allowed models are those of the rung's driver (`AgentRuntime.models()`).

#### Scenario: The notes or the config name a model, or another rung's CLI runs
- **WHEN** the first rung of `agent.tiers` is `claude`, `sonnet`, `medium` and a task starts
- **THEN** its session launches with `--model sonnet` at effort `medium`
- **WHEN** a hand-back follows `next-model: gpt` - **THEN** it is refused as `validation`, naming the allowed models
- **WHEN** the notes say `next-model: opus` and the rung's model is `sonnet` - **THEN** the session launches with `--model opus`
- **WHEN** a lift restarts the session on a rung naming `codex` - **THEN** the session runs in `codex` from the same `task_notes.md`
- **WHEN** a session runs on a rung naming `codex` while `agent.cli` is `claude`
- **THEN** `codex`'s driver reads its transcript, screen, files, provisioning and session log
- **WHEN** the lift writes that CLI's files - **THEN** the sandbox covers every worktree of the task and the git directory each shares
- **WHEN** `agent.tiers` is written and the running CLI lists no models - **THEN** the written ladder stands

#### Scenario: A fresh start begun after a relay carries the relayed round
- **WHEN** a review round is relayed and jagt starts the session fresh before the session reads it **THEN** `task_context.md` ends with that round
