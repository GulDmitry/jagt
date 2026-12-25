## Why

Each contributor guard judged a raw line with a shell regex, and eight fixes in a row were a spelling the regex read differently
from the shell. Four Bash guards also started four JVMs per Bash call.

## What Changes

- The Gradle module `guard` holds every guard: one reader parses the call once, one `bash-call` event answers it in one JVM.
- `no-shell-write-to-tracked` joins the guards.
- `read-first` keeps its read record per tree: a read of a doc in one worktree never counts for an edit in another.
- A repeat edit under a huge log answers in under 300 ms, from 100 ms: a JVM start is counted, a shell start was not.
- The `guards` page would pass 200 lines: its log and archive requirements move unchanged to the capability `archives` (0358), `spec-capabilities` 66 to 67.
- Decision 0362 records it, with the `spawn-owner` entry of `GitTracked` and the four raised rows.
