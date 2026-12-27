## Why

`pitestDiff` on `:stand` mutated `RealWorkRun.main`'s case filter, so its unit test ran a real case on the default engine: a `jagt-stand-<pid>-<millis>` network and volume appeared and vanished on the developer's Docker daemon.

## What Changes

- `RealWorkCorpus.caseNamed` holds the lookup; `RealWorkRunTest`, the only unit test calling a stand entry, goes.
- `StandCleanup.clean` takes the shell `main` passes, so its test runs with a fake.
- Requirement `A test outside the stand group starts no stand run` of `stand-engines` states it; `tests-never-start-a-stand-run` holds it.
