## Why

jagt's herdr sessions ran on the user's own herdr config, the server starter ran its sessions in tmux, a nudge was typed
keystrokes into a working agent, and a closed or exited herdr window showed only on the next poll.

## What Changes

- jagt starts and attaches herdr with `HERDR_CONFIG_PATH` pointing at a config file it writes from the one it ships
  (sidebar rows for each task's tab and state); the user's `config.toml` is never touched. The desktop dist names the tweaks
  for the user's own herdr; none is applied.
- The server starter sets `multiplexer: herdr`; the base image installs herdr v0.9.5 and checks its SHA-256 digest.
- A herdr nudge goes through `agent.prompt` with a wait; a blocked agent reports the nudge failed. tmux keeps sending keys.
- A herdr event subscription runs the reconcile job at once on `pane.exited` and `pane.closed`, started from an
  `@EventListener`; a lost stream resubscribes and reconciles with one `session.snapshot`.

## Capabilities

### Modified Capabilities

- `session-host`: the shipped config, the nudge, the window-end events.
- `server-environment`: herdr in the image and the server starter.