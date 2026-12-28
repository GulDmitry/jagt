## MODIFIED Requirements

### Requirement: Every kind of move has a class in every state
`flow/MoveClasses` SHALL name the regions each kind of move concerns. Each state of them MUST take it by an edge, ignore it with its why or refuse it
under a name. Else building fails, naming both ([0264](../../../docs/decisions/0264-a-move-has-a-declared-class-in-every-state.md)). A fact move
meeting a state with no class SHALL log `move unclassified` and mark the board's head, as does a broken S1 or S5 (`reducer invariant broken`, the
write standing); a claim or a press MUST be refused.
#### Scenario: A state with no class
- **WHEN** a kind of move has no edge and no declaration for a state of a region it is addressed to
- **THEN** building fails with `move Reported has no class in state lifecycle.DONE`
- **AND** a fact met in production without one is logged and marks the head, taking what edges it has
- **AND** a tick landing ABC-42, stopped by `ROUNDS`, breaks S5 (a stopped task takes only the read its stop names): logged, head marked, status landed
- **AND** a step landing two statuses breaks S1 (a status change is one fired edge) the same way
