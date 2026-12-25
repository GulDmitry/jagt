## Why

A port answering an outside read with an `Optional`, a boolean or a collection merges "could not look" with "nothing there": `humanExchangeOpen` answered false for a session record that failed to read.

## What Changes

- `Reading` (`Read`, `Unreadable` with its cause, `Refused` naming the seam, `Gone`) is the answer of a port read.
- `AgentTranscript.humanExchangeOpen` answers a `Reading`; the first seam of the register's P15.
- Row `port-reads-typed` counts every port read still answering an `Optional`, a boolean or a collection; it only falls.

## Capabilities

### Modified Capabilities

- `principles`: a port read answers a `Reading`.
