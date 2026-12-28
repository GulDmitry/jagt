# unpriced-cost Specification

## Purpose
Holds how a cost jagt cannot price counts as a lower bound, and what a shipped task cost; read it before changing a price, a booking or a cost figure.

## Requirements

### Requirement: An unknown price is a lower bound, never zero
A call of unknown cost SHALL count in `unpricedCalls` and add nothing to `costUsd`; a reported cost of 0 stays priced.
Unknown cost means a session turn naming a model with no price row, or a headless envelope or step reporting none.
A total with `unpricedCalls` above 0 SHALL print `≥` in `stats`, `/master` and the median cost per deployed task.
A record without `unpricedCalls` reads as 0. Each unpriced model SHALL log one WARN per process. It adds no board mark.

#### Scenario: A model with no known price
- **WHEN** a session log holds a turn of a model no price row names
- **THEN** its tokens count, `unpricedCalls` is 1, `costUsd` is unchanged and `stats` prints `≥` before the total

#### Scenario: The same model twice
- **WHEN** a session log holds two turns of one unpriced model
- **THEN** one WARN `model unpriced` names it

#### Scenario: A record written before unpriced calls were counted
- **WHEN** a ledger line has no `unpricedCalls`
- **THEN** it reads with 0 and its cost is complete

### Requirement: A model is priced by its exact id
A session turn SHALL be priced only when its model id equals a price row's id, or that id plus a `-YYYYMMDD` date suffix.
Any other id, one merely containing a known name included, SHALL be unpriced.

#### Scenario: A model id merely containing a known name is unpriced
- **WHEN** a session log holds a turn of a model whose id merely contains a known model's name
- **THEN** `unpricedCalls` is 1 and `costUsd` is unchanged

#### Scenario: A dated variant of a known id
- **WHEN** a session log holds a turn of a known id followed by `-YYYYMMDD`
- **THEN** it is priced at that id's row

### Requirement: A Codex session's turns are booked unpriced
With `orchestrator.agent.cli=codex`, each `token_count` event of the session's newest rollout under the worktree's
Codex home that carries usage SHALL book one call: fresh input (input minus cached), cached input and output tokens.
No Codex price is known, so the call is unpriced. An agent CLI keeping no log jagt reads books nothing.

#### Scenario: A Codex turn
- **WHEN** the agent CLI is codex and its rollout holds a `token_count` turn with usage
- **THEN** its tokens are booked, cached input apart from fresh input, as one unpriced call

#### Scenario: A token count without usage
- **WHEN** a `token_count` event carries no usage
- **THEN** nothing is booked for it

### Requirement: A prompt past a row's long-context threshold is charged the long-context rate
A turn whose prompt exceeds its row's long-context threshold SHALL be charged that row's long-context rates for every token kind.
The prompt is input, cache writes and cache reads together. Any other turn is charged the row's standard rates.

#### Scenario: A prompt just over the threshold
- **WHEN** a session log holds a turn of `claude-haiku-5-5` whose prompt is 100001 tokens
- **THEN** all its tokens are charged at the long-context rates

#### Scenario: A prompt at the threshold
- **WHEN** a session log holds a turn of `claude-haiku-5-5` whose prompt is 100000 tokens
- **THEN** all its tokens are charged at the standard rates

### Requirement: A week's cost per accepted task counts every task's spend
`CostPerAcceptedTask.over` SHALL sum the `costUsd` of every task finished in the week, failed, stopped and reworked included.
It SHALL divide that by the number of those tasks that reached DEPLOYED. The week is seven days from the start given to it.
A task without `costUsd` adds zero and counts only if it shipped. A week with no shipped task has no number.
#### Scenario: Spend of tasks that did not ship
- **WHEN** a week finished a shipped task costing 2.00 and a task costing 3.00 that never reached DEPLOYED
- **THEN** the cost per accepted task is 5.00
#### Scenario: A task with no recorded cost
- **WHEN** a finished task of the week has no `costUsd`
- **THEN** it adds zero to the spend and counts in the denominator only if it shipped

### Requirement: A week's cost per accepted task is read in stats
`stats` SHALL end with it for the last 7 days, `≥` before a lower bound, `unknown` where none shipped. It adds no board mark.
A week's number is a lower bound where a finished task of it has no known `costUsd`, or an unpriced call.
#### Scenario: A lower bound
- **WHEN** `stats` is read and a task finished in the last 7 days has no `costUsd`
- **THEN** its line reads `cost per accepted task, last 7 days: ≥ 4.00 USD (1 shipped of 2 finished)`
#### Scenario: Nothing shipped
- **WHEN** no task finished in the week reached DEPLOYED
- **THEN** there is no number, never a division by zero, and `stats` says `unknown (0 shipped of 3 finished)`

### Requirement: A Master read is charged under the kind of call it was
Each read SHALL be metered and logged by its kind: a round `MASTER_REVIEW`, a plan `MASTER_PLAN`, an answer `MASTER_ANSWER`. A stopped task SHALL be
`MASTER_STOP`, a stop triage `STOP_TRIAGE`, the code reviewer's read of a request `REVIEW_SWEEP`. The `master` spend line SHALL sum every Master kind.
The `assistant call tokens` line SHALL carry `promptChars`, the appended prefix's `prefixChars` and the tool results' `resultChars` and `model`.
#### Scenario: A plan is read
- **WHEN** the Master reads the plan of ABC-42 **THEN** it is charged and logged as `MASTER_PLAN`, never as `MASTER_REVIEW`
#### Scenario: A call line names its model
- **WHEN** a reply's `modelUsage` lists `model-small` at 0.01 and `model-large` at 0.5 `costUSD` **THEN** the line's `model` is `model-large`
- **WHEN** a reply's `modelUsage` is empty **THEN** the line's `model` is `unknown`

### Requirement: Every other call is charged under its own kind
Each assistant call outside the Master's SHALL be metered and logged under its own kind:
`TICKET_READ`, `TICKET_TEXT`, `MR_READ`, `COMMAND_MAP`, `INTAKE`, `ROUTE`, `ACCEPTANCE_CHECK`,
`BRANCH_NAME`, `TRACKER_WRITE`, `CUSTOM_JOB`, `REFINE_CHANGE` or `CHANNEL_DELIVERY`.
#### Scenario: A custom job is run
- **WHEN** a custom job runs **THEN** its call is charged and logged as `CUSTOM_JOB`
#### Scenario: A model channel delivers
- **WHEN** a `model` channel makes its delivery **THEN** its call is charged and logged as `CHANNEL_DELIVERY`
