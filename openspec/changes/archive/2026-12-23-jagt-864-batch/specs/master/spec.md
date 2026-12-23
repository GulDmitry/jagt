## REMOVED Requirements
### Requirement: A Master read is charged under the kind of call it was
**Reason**: Moved to `unpriced-cost`, which holds how a cost is booked.
**Migration**: Read it in `unpriced-cost`; the text is unchanged.

### Requirement: A project's protected paths are refused to its sessions
**Reason**: Moved to `guards`, which holds what a refusal leaves on its task.
**Migration**: Read it in `guards`; the text is unchanged.
