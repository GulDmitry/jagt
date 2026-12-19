## MODIFIED Requirements

### Requirement: Done retires checkouts, never in bulk
`done` SHALL end the agent and delete every worktree and checkout the task cut; the branch survives. `prune all` MUST be refused by name.

#### Scenario: Diff worktrees
- **WHEN** `done <task>` with `jagt-diff-*` worktrees **THEN** removed, its project in `jagt.yml` or gone

#### Scenario: A Master read finishing after done
- **WHEN** done removed the worktree and a Master read finishes
- **THEN** nothing is written, the worktree stays gone, INFO "gone"; a file unwritable in a live worktree stays ERROR
