## Why

`AgentTranscript.humanSaid`, `conversationTail` and `sessionLogOf` answered an `Optional`, so a record that failed to read looked like a runtime that keeps none (decision 0368, row `port-reads-typed`).

## What Changes

- The three reads answer a `Reading`: read, unreadable where the record or its search failed, gone where the runtime keeps none.
- A session log search that failed to list the session directory is `Unreadable`, no longer `Gone`: the context read, the open-exchange read and the log search say so.
- Each caller keeps its behaviour: a failed read quotes, carries or revives nothing, as an absent one did.
- `port-reads-typed` falls from 23 to 20.
