## Why

A session pushed and opened its request, then reported `SHIPPING`; jagt ran the verify command only after that, so a red run met an open request.

## What Changes

- `ReportRules.pushOwesVerification` answers from the task chart whether a push would leave before a passed verification run.
- `PushClearance` asks it for a task; `ToolGate` refuses the session's push or host write while it holds, naming `REVIEW_PENDING`.
- Where a project ships by jagt, `JagtDeliveries` pushes and opens nothing for a report owing a run; it waits at `VERIFYING`.
- The report's answer says a push or request goes only after a passed run.
- The brief tells a session to hand back before any push, a check blocked here included.
- The worktree's `pre-push` hook stays as it is: it is written once at the cut and reads no task state.
