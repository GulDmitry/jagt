## Why

Six keys sat on a config record for the schema while a class read them again with `@Value`: two readers of one key, and a rename on one side ran the default silently.

## What Changes

- `McpEndpoint`, `HookEndpoint`, `MacNotifier`, `GithubReleaseFeed`, `AutoUpgrade` and `Recording` take their record by constructor injection: `mcpUrl`, `hookUrl`, `gateUrl`, `terminalNotifierCommand`, `releaseFeed.*` and `replay.file` have one reader.
- A key Spring reads where no record exists yet (a condition, a placeholder, a start-time property) keeps its reader; `ConfigReferenceTest` fails a spelling no record component binds.
