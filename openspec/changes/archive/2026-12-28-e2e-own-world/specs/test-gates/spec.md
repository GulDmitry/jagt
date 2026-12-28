## ADDED Requirements

### Requirement: Each end-to-end context lives in a workspace of its own
Each Spring context of an end-to-end suite SHALL live in a workspace no other context writes.
Governs: `orchestrator-backend/src/e2e/java/dev/jagt/orchestrator/e2e/FlowWorldModel.java`

#### Scenario: Two flow contexts live in one fork
- **WHEN** two cached contexts of `e2eTest` live in one fork, the jobs of each running while the other's flows run
- **THEN** each has its own root, state file, Master token and repositories (`FlowWorldModel.OwnWorld`), so neither acts on the other's task
- **AND** a flow class ending with a task on its context's board fails (`FlowWorldModel.LeavesNoTask`)
