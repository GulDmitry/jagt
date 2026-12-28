## Why

A first run without Claude Code on PATH started, then failed at the first headless read; the installer path needs no `jagt.yml`, so this was the likeliest first failure.

## What Changes

- A start refuses a `claude.command` whose bare name is not on PATH, naming the key and the fix.
