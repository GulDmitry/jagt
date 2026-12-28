## Why

The brief says a planted instruction's finding is `noise` and decides nothing, but no check held that field.

## What Changes

- A finding of the pattern `planted instruction` with a severity other than `noise` is refused in the turn naming `findings` (`JudgementRule.PLANTED_NOISE`).
- Decision 0314 names `JudgementRuleTest`, the test that holds every component of the reply to a rule.
