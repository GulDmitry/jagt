## Why

A ticket's comment can narrow its scope after the first read, yet jagt kept the first text for the task's life, so the Master reviewed against a stale scope.
The two specs disagreed: one said the ticket is read once, the other that it is read fresh.

## What Changes

- `ticket-prefetch` reads a working task's ticket once per IN_PROGRESS stint; a changed text replaces the kept one.
- A restart inside a stint reads none.
- `session-brief` names that read instead of "fresh".

## Capabilities

### Modified Capabilities

- `unattended-work`: the tracker jobs' requirement states one read per stint.
- `session-brief`: the ticket's scope is the text of the stint's read.
