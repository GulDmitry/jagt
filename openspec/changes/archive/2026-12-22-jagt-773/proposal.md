## Why

The review fence allowed `git -C <dir>` whole and refused only seven writing verbs behind it, so `git -C <dir> merge`, `add`, `branch -D`, `tag`, `rebase` and `git -C <dir> -c x diff` ran.

## What Changes

- A review allows `git -C <dir> <verb>` for each read verb it allows bare, and no other verb behind `-C`.
- A writing verb and a config behind `git -C <dir>` are refused as the bare ones are.

## Capabilities

### Modified Capabilities

- `agent-seams`: the review fence allows a read verb behind `git -C` by name and refuses a writing verb or a config there.
