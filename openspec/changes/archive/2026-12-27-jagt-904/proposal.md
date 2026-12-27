## Why

A live trial of the model channel found three defects in code:

- The startup check compared a channel's `tools` with `claude mcp list`, which ignores `assistant.mcpConfig`, so a pinned server was refused.
- A test send's delivery key was constant, so each later test of a channel found its own earlier post and answered `skipped`.
- The `notify` answer named no reason for `skipped`, and the `notification skipped` line did not either, so a test send hid why it did nothing.

## What Changes

- `ChannelServers` answers the servers a channel run can load: the `mcpConfigFor(CHANNEL_DELIVERY)` declaration when set, else the CLI's list. `DeclaredServers.of` reads that declaration; `ReadOnlyTools` uses it too.
- A test send gets a fresh delivery key per send; real points keep one key per delivery.
- `Delivery.Skipped` carries the channel's reason; `notify` and the `notification skipped` line show it.
- `docs/development.md` says what `instance start` and `stop` do to a copy's `jagt.yml`.
