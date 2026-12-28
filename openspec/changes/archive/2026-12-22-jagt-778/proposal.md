## Why

A code host failing git transport (`Could not read from remote repository`) failed every fetch of a merged read with a WARN while the board's head stayed quiet: only the host CLI's calls fed the reach mark, so ship, sweep and deploy were not held.

## What Changes

- A git fetch, push or ls-remote failing on the remote's transport marks that code host's reach lost, as a CLI refusal does.
- A failure of the repository itself (missing ref, not a git repository) marks nothing.
- A later git success on the host, or a CLI sign-in read that holds, ends the mark.

## Capabilities

### Modified Capabilities

- `attention`: a git transport failure is a lost reach of the code host.
