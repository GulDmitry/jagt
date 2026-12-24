## Why

`plan.md` showed the idea, the defect and every file or mapping at one weight, so the human read all of it to find what needed a judgement.

## What Changes

- A plan opens with an always-open summary: the idea, what was wrong, the acceptance criteria and the open decisions.
- Each implementation section is a `<details><summary>` block, rendered collapsed in the Artifacts tab; its summary wears the changed mark when a line inside it changed or left since the last approval.
- jagt reads criteria, repositories and the probes block inside such a section as outside one; a `<details>` line ends the heading's lines above it.

## Impact

- `board-diff`: two requirements added; its Purpose names the plan's folded sections.
