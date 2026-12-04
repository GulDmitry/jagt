## MODIFIED Requirements

### Requirement: A worktree carries what the project needs
`worktree.copyGlobs` SHALL copy gitignored files (`.env`, key, cert) into every new worktree at the same path, again on `refresh`. A repository's own
`CLAUDE.md`, `AGENTS.md`, Codex config and git hooks MUST stay untouched and in force, jagt's briefing and guard beside them.
#### Scenario: A gitignored key
- **WHEN** `worktree.copyGlobs` names `.env`
- **THEN** every new worktree has it; `refresh` (Session tab, `refresh_files`) replaces it unless git tracks it there, ending `finished` or `failed`
