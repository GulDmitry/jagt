## MODIFIED Requirements

### Requirement: The Master is a headless run per role, not a window
One headless run per brief role SHALL read each round in the worktrees and present `agent.sandbox.allowWrite` dirs, loading no worktree setting.
jagt SHALL store each answer with the hand-back it asked about (`MasterReview`), `master-review.md` only its rendering;
a round SHALL cost one heavy read per role it applies to, charged as `master`, later roles reading the cached round.
#### Scenario: What a role may call
- **WHEN** a role reads
- **THEN** read-only git, `-C` naming a worktree, plain words, option by option, `--no-ext-diff --no-textconv`
- **AND** Read, Grep and Glob take absolute paths into each listed worktree, never `cd`, cat, ls or find; a denial is counted per kind in its log line
- **AND** only the MCP tools `allowed-tools` names, it writes nothing; jagt refuses any other call, your allow rules included (`ReadGate`)
