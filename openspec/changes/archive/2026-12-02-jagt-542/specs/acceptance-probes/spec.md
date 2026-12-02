## MODIFIED Requirements

### Requirement: jagt runs the probes at VERIFYING
A hand-back of a task carrying probes SHALL wait at VERIFYING. Once the project's command passes, `VerifyJob` SHALL
run every probe, five minutes each.
A probe runs in the worktree of the repository it names, the primary one where it names none, with `PWD` set to it.
Each result SHALL be recorded with its output's last 20 lines.
A command SHALL run under `ToolGate` and the worktree's own git hooks (`PlanProbing`).

#### Scenario: A probe fails, or names a repository
- **WHEN** a probe fails
- **THEN** the session gets that probe and its output, and the task is IN_PROGRESS
- **WHEN** a task of repositories `api` and `front` carries `command repo=front npm test`
- **THEN** it runs in `front`'s worktree, `PWD` included

#### Scenario: A probe the guard or the worktree refuses
- **WHEN** a command probe is `git push origin main`
- **THEN** it never runs and fails with the guard's refusal
- **WHEN** an `artifact` resolves outside the worktree
- **THEN** it fails

