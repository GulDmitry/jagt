## Why

The dry record listed no documents, so no case could pin that a role's report shows in the Artifacts tab (JAGT-954), and no dry case named a ship after a deploy (JAGT-953).

## What Changes

- The dry session leaves `acceptance-report.md` in its worktree; the record lists each task's documents beside its plan gate.
- Corpus cases T8 (a role's report is listed) and T9 (a ship after a deploy, expected-red: the dry run never deploys).
- The expected-red rule is its own requirement, so the dry requirement stays under the length limit.
