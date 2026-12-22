## MODIFIED Requirements

### Requirement: An acceptance read's flows are run
After an acceptance read, jagt SHALL run the flows the read named, each with its criterion, on the environment it named, in the deployed worktree.
With `flows.driver` set, the accept prompt names the flows repository, asking each flow's id (`@AC-n` tag, else title) and criterion.
A read naming no flow runs nothing and adds no row. An asked id SHALL select only the flows whose id equals it.

#### Scenario: No flow named
- **WHEN** the read names no flow **THEN** no run starts and the report holds the read's rows alone
- **WHEN** the read names `ABC-31` and the suite also holds `ABC-312` **THEN** only `ABC-31` runs

## REMOVED Requirements

### Requirement: A flow is selected by its exact id
**Reason**: folded into "An acceptance read's flows are run" to keep the page within its line limit.
**Migration**: that requirement and its scenario state the exact selection.
