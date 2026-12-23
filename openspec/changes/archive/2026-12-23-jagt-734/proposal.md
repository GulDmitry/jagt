## Why

The code reviewer has a log feed (`ROLE_code-reviewer`) but no `ModelRole` bean, so the board shows no chip and its log cannot open.

## What Changes

- `CodeReviewerModelRole` declares the role `code-reviewer`: it runs while its folder is installed and `roles.code-reviewer.enabled` holds.
- The board's head shows one chip for it, as for the Master, acceptance and triage.
- The code-review spec no longer says the role shows nothing on the board: its log chip is the one mark.
