## Why

The Master's rules lived in prose a model skips, and a stop was put to it by a trigger list beside the stop kinds.

## What Changes

- Each Master rule with an outcome is a component of the reply `Judgement`, its brief line naming it in backticks, with one check refusing a breaking reply in the turn (`MasterReplyRule`); `MasterReplyRuleTest` holds that every component has a rule.
- A `ready` verdict beside a blocking, wrong or unproven finding is refused in the turn, not counted as not ready afterwards.
- `MasterStopKinds` is a total `switch` over `StopKind`: a stop of an unnamed kind goes to the human with no model call.
- The fitness row `master-rules-are-fields` counts the brief lines with an outcome word and no field or press id, a ratchet to 0.
