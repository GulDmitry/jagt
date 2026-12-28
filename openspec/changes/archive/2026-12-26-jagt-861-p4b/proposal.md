## Why

Register row P4, review of its first slice: the stop answer was counted a field with no check, a silent `human`; the role table and the session's statuses are not reply fields.

## What Changes

- A stop answer whose first line is no `lift`, `return` or `human` with words after it is refused (`UnclearStopAnswer`) and asked again once; still unclear, the stop is the human's, logged.
- `master-rules-are-fields` no longer counts a role table's `PanelRole` components as fields; `session-rules-are-fields` no longer counts a status.
