## MODIFIED Requirements

### Requirement: Every call a session needs is pre-approved
Claude Code's auto-mode classifier blocks calls not pre-approved: the backend SHALL make none; the committed root `.claude/settings.json` covers
sessions there. Every sub-agent worktree's generated `.claude/settings.local.json` MUST carry `enableAllProjectMcpServers: true`,
`permissions.allow: ["mcp__jagt-orchestrator", "Bash(git:*)"]` and `agentAllowedTools`. It SHALL list in `claudeMdExcludes` the absolute path of each
`CLAUDE.md`, `CLAUDE.local.md` and `AGENTS.md` in a folder above the worktree, and carry no such key where there is none.

#### Scenario: A worktree setting is missing, or the generated settings change
- **WHEN** a worktree lacks either - **THEN** `ship` / `feedback` stall on an invisible prompt, or `git commit` freezes
- **WHEN** they change while a worktree already exists - **THEN** it keeps its old file until patched or re-created: only `initialize_task` writes it

#### Scenario: A worktree lies under another project's rule files
- **WHEN** a folder above the worktree holds `CLAUDE.md`, `CLAUDE.local.md` or `AGENTS.md` - **THEN** the settings list each in `claudeMdExcludes`, so the session loads only its own project's rules
- **WHEN** no folder above the worktree holds one - **THEN** the settings carry no `claudeMdExcludes`
