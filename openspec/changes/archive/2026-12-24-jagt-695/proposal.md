## Why

After acceptance asks on a deployed task, the human cannot tell from the log which sha and environment it checked, nor how it ended.
A role log has no text filter, and a card shows no role's result but `accepted`.

## What Changes

- Every acceptance ending logs one `acceptance ended` line with task, sha, environment url and verdict; an asks or dispute line carries its question.
- The role-log pane gets one text filter matching any field of a line, for every role.
- A model role's result on the deploy tip shows on the card (design in the task notes).
