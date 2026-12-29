## Why

A request whose pipeline is red only in a trigger bridge's child pipeline lists no failed job on the parent, so the round read UNPARSED
and relayed neither the red nor the open threads.

## What Changes

- The GitLab failed-job read follows each failed bridge to its downstream pipeline, at any depth up to three, and names the jobs found there.
- A failed bridge whose child is not read makes the read a failure, never an empty list.
