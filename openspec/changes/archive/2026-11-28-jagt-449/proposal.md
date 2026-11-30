## Why

A session blocked on a local check it cannot run, such as a registry token its machine lacks, ships and lets the request's pipeline verify it, or ships and reports the check as not run.
That report was prose, so nothing held the deploy of a change no one verified.

## What Changes

- `update_agent_status` takes `unverified`, the checks nobody ran; the task keeps them beside its checks.
- While they stand, no green pipeline read on the request's head and nothing live, the Master and `deploy.onApproval` deploy nothing and an `APPROVED` task is the human's.
- The board lists them in the card's status tip. A green pipeline read or the human's own `deploy` ends the fact.

## Capabilities

### New Capabilities

### Modified Capabilities

- `protocol`: a report names the checks nobody ran.
- `attention`: checks nobody ran make an approved task the human's.
- `master`: the Master deploys nothing while they stand.
