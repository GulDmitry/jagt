## Why

Every line `testsFor` printed began `timeout <s>`; macOS with coreutils installs only `gtimeout`, so each printed line failed with "command not found".

## What Changes

- `testsFor` resolves the binary once from PATH (`timeout`, else `gtimeout`) and prints the resolved name; with neither, lines print with no prefix and stderr names both.
