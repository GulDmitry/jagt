## Why

A session reported `CI_POLLING` straight from `IN_PROGRESS`; the task skipped `VERIFYING` and the project's `verifyCommand` never ran.

## What Changes

- The report edges redirect `SHIPPING`, `CI_POLLING` and `CI_FAILED` reported owing a run from a status before the code is verified to `VERIFYING`.
- `VerificationGateProperties` checks every such report against every reported status.
- Kept: a project owing no run, a question, a round after verification, a human's press, a landing the host's reads decide.
