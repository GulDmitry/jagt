## Why

The harness guard refuses a fix commit without `Spec` and `Class`; `FixedBugCommits` did not, so a commit made outside the guard passed the rule test.

## What Changes

- `FixedBugCaseFitness` fails a Defect-family commit lacking `Spec` or `Class`, or whose `Spec` is not a verdict and a requirement link.
- Commits of the release range made before the two trailers existed are rows of `fixed-bug-exceptions.txt`.

## Capabilities

### Modified Capabilities

- `spec-changes`: a Defect-family commit also carries `Spec` and `Class`.
