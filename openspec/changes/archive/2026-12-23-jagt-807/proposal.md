## Why

A verify run that prints nothing proves nothing, yet a green exit hands the round on.
A project had no way to say which checks must show up in that output.

## What Changes

- `projects.<p>.requiredChecks` names the checks that must leave output; empty by default.
- A verify run whose output lacks one, or a project listing one with no `verifyCommand`, goes back to the session as a failed check naming it.
- A project listing one owes a verification run.
- `ship` is refused, naming the check, while the task's `unverified` list names a required one.

## Capabilities

### Modified Capabilities

- `protocol`: a project's required checks leave output, else the hand-back or the ship is refused.
