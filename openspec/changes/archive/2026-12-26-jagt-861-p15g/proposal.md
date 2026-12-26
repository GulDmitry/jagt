## Why

`AgentTranscript.lastSessionActivity`, `lastContextTokens` and `contextTokensOf` answered an `OptionalLong`, so a record that failed to read looked like one the runtime keeps none of (decision 0368, row `port-reads-typed`).

## What Changes

- The three reads answer a `Reading<Long>`: read, unreadable where the record failed to read, gone where the runtime says nothing.
- A session whose context failed to read keeps its prompt, as an unsaid one does.
- A session whose activity failed to read is no longer taken as idle forever: its part restarts for the context limit only on a read activity.
- `port-reads-typed` falls from 26 to 23.
