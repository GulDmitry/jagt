## MODIFIED Requirements

### Requirement: Two jobs keep the machine tidy
Each of these jobs SHALL do its one thing unasked:
- `jarwatch`: each minute, tells you the jar this process runs from was rebuilt underneath it.
- `orphanscan`: at startup, deletes jagt's own worktree residue and warns about leftovers holding work or secrets.
`run <job>` SHALL make one job due at once instead of at its interval.

#### Scenario: A husk of a worktree, work that landed
- **WHEN** a worktree directory jagt cut has lost its checkout and holds no copied secret, whatever a build or a tool wrote there since
- **THEN** `orphanscan` deletes it at startup
- **WHEN** you run `run orphanscan`
- **THEN** it runs at once; a job already running, or one nobody declared, is refused
