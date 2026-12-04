## Why

The pre-ship review saw only a task's ticket title and diff, so a log-only step the human approved was flagged as a
missing fix and a guard on an unproven cause was asked for.

## What Changes

- The pre-ship review gives the code reviewer the task's approved plan as the change's description.
- The reviewer's brief judges a diagnostic step against that plan, and a fix for an unproven cause is a finding.
- A roleEval case gives the reviewer a log-only plan narrower than its bug ticket.
