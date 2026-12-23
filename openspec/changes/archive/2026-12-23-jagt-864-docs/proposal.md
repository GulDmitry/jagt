## Why

The batch gate failed its size limits: a spec page past 200 lines, a line past 150 characters, a sentence past 25 words,
a requirement past 500 characters, 59 specs where 58 are allowed, and a symbol no code holds.

## What Changes

- Specs keep every fact and shed lines: merged WHEN/THEN lines, dropped blank lines, split sentences, split requirements.
- `cost-per-accepted` folds into `unpriced-cost`: both hold how a cost reads in `stats`.
- `task-writes` names `TaskReducer.reduce`, the reducer's real entry.
