## Why

Signs stamped at one instant gave the phase of whichever arrived last: an end and a restart, or a halt and the start of work,
left a session stopped or alive by delivery order. The property meant to catch it never ran: a Jupiter `@Tag` on a jqwik
property skips it.

## What Changes

- `flow/session/TieRank` ranks what stands on a session at one instant: restart, end, start of work, failed turn, ended turn, call.
  `SessionSign` applies a halt or a start of work only where it ranks no lower than what stands; a lower sign keeps its other effects.
- `Restarted` names its reason: a restart is the one idle halt that carries a cause.
- Property `phase-is-a-function-of-signs` draws any multiset of signs per instant, the `Read` sign and a restart of the backend.
- `SessionRegionsTest` pins every edge of the chart's session region.

## Open

A turn end or failure has no edge from a failed or gone session and is dropped; beside a call of one instant the drop
reads the phase before the instant, so those two still depend on arrival. A stored marker of the halt's kind would settle it
and moves `state.json`: the owner's call.
