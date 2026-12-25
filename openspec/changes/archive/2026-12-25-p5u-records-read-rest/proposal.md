## Why

Five keys sat on a config record for the schema while a class read them again with `@Value`: two readers of one key, and a rename on one side ran the default silently.

## What Changes

- `PlatformCheck`, `PressLog`, `DataFolderStart`, `WorktreeProvisioning` and `StartupValidation` take `SeamChoices`, `RunProperties` or `LaunchProperties` by constructor injection: `terminal`, `interactionLog`, `previousData`, `agentAllowedTools` and `startupChecks` have one reader.
- An unset key keeps the default its reader names.
