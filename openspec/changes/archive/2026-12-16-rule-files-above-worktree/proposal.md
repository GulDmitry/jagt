## Why

A worktree can lie under a folder, such as a data folder kept in another checkout, whose ancestors hold `CLAUDE.md`, `CLAUDE.local.md` or
`AGENTS.md`. Claude Code loads every ancestor's rule files into each call, so a session reads another project's rules and pays their tokens on every turn.

## What Changes

- The generated `.claude/settings.local.json` carries `claudeMdExcludes`: the absolute path of each such file in a folder above the worktree.
- A worktree with no such file gets no key.

## Impact

- `runtime` spec: requirement "Every call a session needs is pre-approved" gains one scenario.
