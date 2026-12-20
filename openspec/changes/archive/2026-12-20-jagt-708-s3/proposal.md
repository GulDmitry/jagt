## Why

A live task's plan review returned one finding per round: five rounds in 10 minutes, 24 status flips. Sessions asked open questions one per round, and a third of the rounds re-ran unchanged checks.

## What Changes

- The Master returns every plan finding in one round; a plan still holding findings after two rounds becomes one question to the human.
- The session answers every finding before it hands back, reports a round's open questions in one `outcome=question`, takes a reversible in-plan choice itself, runs a check once per change, and writes a `Next:` notes line.
- A plan the Master returns with findings pings no one, pinned by a test.
- Out of scope: a ceiling on fresh starts, the Master answering from the plan, a question blocking only its slice.

## Capabilities

### Modified Capabilities

- `master`: scenario "A round is not ready" gains the plan-round rule.
- `session-brief`: new "A session asks once per round and checks once per change"; page budget kept by merging scenarios.
- `attention`: scenario "A step the Master may not take" gains the returned plan.
