## Why

A plan states what its session means to change, yet no read compares the diff with it: a file nobody planned reaches the Master as a diff line among many.

## What Changes

- `plan.md` MAY hold a `## Files` section; jagt parses it like the probes block.
- A review round quotes each changed file the section does not list and no `side-change:` or `agent-file:` line names; a plan with no section is quoted as "plan lists no files".
- The `plan` step asks the session for the section.
- The Master treats the quote as advice: it never stops a round and never refuses `ready`.
