## Why

A rule of a shipped role brief with no eval case is caught, when a model ignores it, only by a human. 26 fixes of S5.1 were
prompt-only rules no case exercised.

## What Changes

- A case under `roles/<role>/eval` may carry `covers:`, quoted fragments of the rule lines it exercises.
- Row `brief-rule-has-eval-case` (`BriefRuleCasesFitness`) counts a `must`, `never`, `always` or `only` line of a role's
  `brief.md.dist` or `cases.md.dist` that no fragment names, and a fragment naming no rule line; a ratchet that only falls.
- The Master round `a plan linking the section of the document the request names` pins the source-of-truth rule.
