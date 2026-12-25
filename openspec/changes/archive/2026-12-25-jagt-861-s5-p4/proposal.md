## Why

The brief lines of the other roles had no check that a line with an outcome word names a field of its reply, and the Master row
counted three lines that name a field only in prose.

## What Changes

- Three Master lines name their field: `severity` (a finding asking for a config or wiring test), `question` (what only a deploy can show),
  `findings` (a configured behaviour); their `covers:` fragments follow. `master-rules-are-fields` ratchets from 13 to 10.
- Row `role-rules-are-fields` (`RoleRulesFitness`) counts the same lines of the session, acceptance, code-reviewer, triage and refine briefs
  against their own reply types, a ratchet at 64 that only falls.
