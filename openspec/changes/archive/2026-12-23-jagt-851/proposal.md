## Why

Task state was written by raw updates in many classes, so a write skipped the chart and the move journal.

## What Changes

- What jagt keeps on a task about its own work (marks, refusals, usage, spend, human waits) is a bookkeeping move applied through the reducer and journalled.
- A statechart kind of move may be declared bookkeeping: it concerns no region and no role, and takes no edge.
