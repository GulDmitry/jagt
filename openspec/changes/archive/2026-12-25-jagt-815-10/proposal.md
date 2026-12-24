## Why

The refine spec holds 234 lines against a 200-line page budget. The proof of a check or a rule is its own subject: split it into a capability of its own.

## What Changes

- The two requirements on a check's or a rule's proof leave `refine` and become the capability `refine-change`, reworded to fit the sentence and line budgets.
- `refine` keeps the once-per-interval scenario under the requirement that proposes a decision record.
- `spec-capabilities` rises 60 to 61 by decision 0349.

## Capabilities

### New Capabilities
- `refine-change`: how a model's change for a check or a rule is written and proven.

### Modified Capabilities
- `refine`: loses two requirements, gains a scenario.

## Impact

`openspec/specs`, `fitness.yml`. No code changes.
