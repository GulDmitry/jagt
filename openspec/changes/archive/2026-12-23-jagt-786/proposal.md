## Why

Only jagt's own backlog guard asks a task for its spec requirement, its module and architecture kind, and whether a fix stays in today's architecture. A user's task session was not asked, so a bug could be fixed without that analysis.

## What Changes

- The session brief's plan rule asks a task session's `plan.md` for the same lines, from the project's own specs and architecture docs where it has them; none where it has none.
- A fix needing a new architectural pattern is `outcome=question` before any code.
- The Master answers not ready, naming the missing line.
- The requirement sits in spec-changes beside the guard's own rule, since the session-brief page is at its line budget.
