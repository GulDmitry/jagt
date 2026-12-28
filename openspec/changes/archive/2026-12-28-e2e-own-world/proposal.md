## Why

Every cached `e2eTest` context of one fork lived in one static workspace: one `state.json`, one `jagt.yml`, one Master token file, one repository.
A context kept running its jobs while the next class's context ran its flows, so each acted on the other's tasks and token, and 5 to 13 flow cases went red in a full run while each passed alone.

## What Changes

- `FlowWorldModel.OwnWorld` creates a workspace per Spring context; a flow reads it from its context (`FlowWorldModel.workspace`).
- `FlowWorldModel.LeavesNoTask` fails a flow class that ends with a task on its context's board.
