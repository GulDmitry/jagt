## Why

A case the dry run cannot open a task for, such as a multi-repository ticket the router cannot place, aborted the whole run before its end line was read.

## What Changes

- A case marked `red` that opens no task is reported as expected-red, not failed.
- The corpus gains the first-day cases and one case per happy-path flow; every case names its `dry` line.
