## Why

jagt refused 434 Master tool calls since 2026-12-11 and logged only a warning: no board shows them, no check counts them.

## What Changes

- The read gate counts each refused call on the task its read was made for, in the task's refusal counts.
- The card's title hover shows that count; it replaces the unseen warning and takes no space on the card.
- A test pins every refusal path of the read gate to the count.

## Capabilities

### Modified Capabilities

- `board-workspace`: the title hover carries the task's refused reads.
- `debug-reads`: a refused read is counted on its task.
