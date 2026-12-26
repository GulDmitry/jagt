## Why

The code host answered a refused credential and a transport failure as an empty `Answer`, so a caller could read "the host holds no resolved note" for "the host was not read".

## What Changes

- `CodeHost.resolvedNotes` answers a `Reading`: `Read`, `Refused` naming the CLI whose credential the host rejected, `Unreadable`, or `Gone`; the second seam of the register's P15.
- `DraftBlocks` counts a note resolved only from a `Read`.

## Capabilities

### Modified Capabilities

- `principles`: a port read answers a Reading, with the code host's refused read.
