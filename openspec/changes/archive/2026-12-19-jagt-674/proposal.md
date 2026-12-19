## Why

Calls above 150K context took half of task-session tokens measured over 112 sessions (2026-12-16): each call resends its whole context.

## What Changes

- A prompt to a session whose last call passed `orchestrator.agent.contextLimit` (default 150000, `0` never) starts a fresh session, as a cold prompt does.
- The hand-over line names the context threshold.
- A session whose context is unread keeps its prompt.
- Out of scope: interrupting a turn, compaction inside the CLI, the cache lifetime rule.

## Capabilities

### New Capabilities

### Modified Capabilities

- `cold-prompts`: a new requirement holds the context limit.
