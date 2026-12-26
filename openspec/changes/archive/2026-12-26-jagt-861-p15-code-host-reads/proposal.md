## Why

Six code host reads (open threads, request fingerprint, open request, failed jobs, pipeline on a commit, pipeline on a branch) answered an empty `Answer` for a failed read and for nothing there alike.

## What Changes

- The six reads answer a `Reading`; `Observation.Cause` gains `UNREACHED`, a host jagt could not reach.
- A deploy and an infrastructure re-run keep treating `Refused` and `UNREACHED` as jagt's lost reach, no failure of the read.
- `ChosenPipelines` logs the host's own words of a failed read once; callers log the reading's words as the cause.
- The `INFRA` stop for jobs that cannot be listed names the reading's words; the host's words stay in the log.
- `port-reads-typed` falls from 36 to 30.

## Capabilities

### Modified Capabilities

- `principles`: a code host read the host could not reach.
- `infra-wait`: evidence of a stop on an unlistable read.
