## Why
A command probe written with the brackets of its usage hint, `[exit=0]`, was ratified with the bracket word as its program and failed as an unstartable command with no cause.

## What Changes
- A `command` line whose first word after the options is a bracketed option is refused, naming the line without brackets.
- A probe that cannot start shows the spawn cause in its excerpt.

## Impact
- `protocol/plan/PlanProbes`
- `service/plan/PlanProbing`
