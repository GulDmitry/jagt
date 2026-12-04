## Why
A task stopped on a repeated verification failure whose base no longer compiled; the stop read as the session's failure and a lift could only fail again.

## What Changes
- A repeated verification failure whose failing files the task's changes do not include stops on `BASE_RED`, naming those files; its advice waits for the base to compile.
