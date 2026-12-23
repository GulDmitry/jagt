## Why

Intake starts every ready item, and `TicketFacts` holds no link between items. A ticket whose text names another ticket as its precondition
had its session build the other ticket's work, or its deploy run before the other's.

## What Changes

- The session brief tells a session to name an unstarted or undeployed precondition ticket instead of building it.
- A task asks naming that ticket; the Master answers by its tracker status. A deploy needing another task's deploy reports `outcome=wait`.
- No new intake mechanism: intake keeps no hold and no queue.

## Capabilities

### Modified Capabilities

- `infra-wait`: a precondition ticket is named, never built.
