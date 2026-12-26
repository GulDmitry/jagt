## Why

`WindowScreen.screenOf`, `exitTail` and `agentCommand` answered an `Optional` and threw on a failed read, and `WindowStream.open` answered an `Optional`: a caller that caught the throw took a window it could not read for a window with nothing on it (decision 0380, row `port-reads-typed`).

## What Changes

- The three window reads answer a `Reading`: `Read`, `Gone` where no window holds the task, `Unreadable` where the window is there and fails.
- `WindowStream.open` answers a `Reading` of the view: `Gone` for no window, `Unreadable` for a window that cannot be opened.
- `ReviewReader` hands a `Billed` to `ReviewRound`, `TaskResume` and `RequestClosedRead`, so the typed cause is read past it.
- `HostMachine` and `EnvironmentProbe` answer the machine's own facts and a yes/no probe: no outside read, listed beside the other non-reads.
- `port-reads-typed` falls from 9 to 0.
