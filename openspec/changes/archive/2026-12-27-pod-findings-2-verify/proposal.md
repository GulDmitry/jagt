## Why

A session planned "Verify command: git diff --check" and listed "verify command" as `unverified`, while jagt ran the project's `verifyCommand` at VERIFYING: the brief never said who runs it.

## What Changes

- The session brief's plan paragraph says jagt runs the project's verify command, then the probes, at the hand-back; the plan names none and `unverified` lists none jagt ran.
- Requirement `A verification command reruns clean, and a revert saves first` of `session-brief` states it; `SessionBriefTest` pins the line and roleEval case 43 measures it.
