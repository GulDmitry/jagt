## MODIFIED Requirements
### Requirement: Arguments are read into the message
`MessageTool` SHALL be the one path from the wire to a verb: arguments are read into the message and judged before the tool runs. A field the message
does not declare is ignored, so a CLI a version ahead is not rejected; one misspelling a field the call left out is refused. A blank field reads as
absent and a padded one is stripped, the same for every message (`protocol/Wire`).
#### Scenario: An unknown, a misspelled or a blank field
- **WHEN** a call carries an undeclared field **THEN** it is ignored and the rest judged
- **WHEN** a call sends `task_id` and no `taskId` **THEN** it is refused naming `taskId`, never run on the caller's own task
- **WHEN** a field is blank or padded with spaces **THEN** the blank one reads absent and the padded one is stripped

### Requirement: A session may declare that no plan comes first
`update_agent_status` SHALL take `outcome=no_plan` with status `IN_PROGRESS`, its message the reason; the report opens the
plan gate ([task-flow](../task-flow/spec.md)). For a task opened in `plan` mode it SHALL be a violation of `outcome`.
#### Scenario: Declared in plan mode
- **WHEN** a session of a `plan`-mode task reports `outcome=no_plan` **THEN** it is refused as a violation and the plan gate stays closed

### Requirement: A session may say only the human can unblock it
`update_agent_status` SHALL take `outcome=permission`: a question stopped on a call the CLI denied, recorded as the
task's `PERMISSION` report, which nothing standing in for the human answers ([master](../master/spec.md)).
#### Scenario: Edits denied in the deploy worktree
- **WHEN** a session reports `outcome=permission` **THEN** the card reads `NEEDS INPUT: permission: …` and the Master leaves it to you

### Requirement: The shape and the tool are declared once
`protocol/Schema` SHALL render what a caller is given out of the fields a message declares. An enum comes from
whatever enumerates it (`ReportLandings.reportable`), never a list beside it. The report tool's `status` and `outcome` choices SHALL be
the replies the caller's open step takes (`AllowedReplies`), narrowed from the declared choices (`Schema.narrowing`), never widened;
a caller with no open step, or the Master, gets them all.
#### Scenario: A status is added
- **WHEN** a session may report a new status **THEN** the schema offers it with no other edit
#### Scenario: The open step takes few replies
- **WHEN** a session lists tools while its step takes only `IN_PROGRESS` with `progress`
- **THEN** `update_agent_status` offers `IN_PROGRESS` and the outcomes `progress` and `no_plan`; the Master's list offers every status

### Requirement: A session's refusal is a correction
A refusal SHALL come back from the session's call, never a block or a human's question. `surface/mcp/refusal/ToolFailure` reads
what comes next off what the handler threw: `validation`, a wrong argument, is fixed and resent; `business` (a
`flow/view/Refusal`: what jagt holds refuses) and `permission` are the answer; `transient` alone is `retryable`.
#### Scenario: The board is full
- **WHEN** a session asks for a 25th task, or hands back owing its notes **THEN** it is refused as `business`, not `validation`

### Requirement: A hook's post is filtered, not refused
`protocol/SessionHookReport` SHALL filter what a hook posts, never refuse it: what jagt cannot believe is dropped, logged once.
A hook SHALL name the session start it was sent from in `X-Session-Start`, read from its process's environment; its sign lands on that start.
#### Scenario: An unbelievable log path, a restarted session
- **WHEN** a hook posts a relative path, or one holding a NUL character **THEN** it is dropped as a violation, never thrown, the rest kept
- **WHEN** a hook's sign names a session start the task has moved past **THEN** the reducer drops it with `read dropped stale`, the task unchanged
- **WHEN** a hook names no start, or one that is no count **THEN** its sign lands on the start the task stands at on arrival

### Requirement: A paid read is judged and asked again
For a paid read jagt is the sender: `protocol/TicketRead`, `RoundRead` and `RowStatusRead` SHALL judge the answer, and its violations ride into
the next ask: the identical question returns the identical answer. A verdict, press and row status are types, never Strings.
#### Scenario: A false "does not exist"
- **WHEN** the read says a ticket that plainly exists does not **THEN** it is asked again, up to 3 times, each attempt told what the last got wrong
#### Scenario: The wrong ticket
- **WHEN** the read answers about a different key, or with no key or link **THEN** no task opens, and the message says why
#### Scenario: Prose instead of the object
- **WHEN** a paid call answers in prose, not the schema's object **THEN** it is asked once more at once, both calls billed; a failed call is not
#### Scenario: A word outside the vocabulary
- **WHEN** a review answers a verdict, or an acceptance row a status, that names none of the declared words
- **THEN** it is asked once more, told the field, then failed with its cause on the card; an undeclared field is ignored

### Requirement: A ticket read loads no built-in tool
A ticket read SHALL load no built-in tool. `ReadGate` SHALL refuse any call but MCP reads (`get*`, `list*`, `whoami`,
`discover*`…, `*discussions*`, `*notes*`, no `*_delete` mid-name) and `allowed-tools`. A bare server there means its reads,
your allow rules included; unreachable, every call. An answer never reaching it is discarded; a refused read is not repeated.
#### Scenario: A read named by what it returns
- **WHEN** a round's read calls `mr_discussions`, `whoami` or `discover_tools`, then a tool the gate refuses
- **THEN** the first three run, and the read fails once, never asked again for the same refusal
#### Scenario: No server reaches the tracker, or no summary
- **WHEN** no MCP server reaches the tracker of `do ABC-42 <project>` **THEN** the read fails naming what stopped it, and the task carries no title
- **WHEN** the item has no summary **THEN** a short title comes from the description; a link is never invented

### Requirement: An MCP caller is a task or the Master, never assumed
A call whose `X-Working-Directory` lies in a task's worktree SHALL be that task's. Else it SHALL present the
`master-token` beside `state.json`, drawn at each start (`surface/mcp/refusal/MasterToken`), to be the Master's, or be refused 401.
#### Scenario: Nobody in particular
- **WHEN** a tokenless `curl`, or a worktree no task holds, calls **THEN** it is refused, never the Master
- **WHEN** a caller names an unknown tool **THEN** the refusal lists its tools
#### Scenario: What a sub-agent sees
- **WHEN** a sub-agent lists or calls tools
- **THEN** it has `update_agent_status`, `notify_user`, `open_code` and `refresh_files`; every other tool is the Master's alone

### Requirement: A tool says whether it changes anything
`McpToolRegistry` SHALL take an `Effect` for every tool, and `tools/list` SHALL carry `readOnlyHint` from it. A read, or a
report to jagt, SHALL be `REPORTS`; every other tool SHALL be `CHANGES`.
#### Scenario: A session where only calls that change nothing go through
- **WHEN** a session runs where only calls that change nothing go through **THEN** it still reports its status and its question to the board

### Requirement: A session may ask for another repository
`update_agent_status` SHALL take `needsProject`, a key the session's briefing lists, with `outcome=question` alone. A key
that is not configured, or that the task already holds, SHALL be a violation naming the keys there are. jagt SHALL
record the request on the task (`TaskState.repoRequest`) until a repository is added or the session reports anything else.
#### Scenario: A session asks for a configured project
- **WHEN** a task in `alpha` reports `outcome=question` with `needsProject: schemaRegistry`
- **THEN** the request is recorded on the task and the question reaches the board
#### Scenario: An unknown or held key
- **WHEN** `needsProject` names a project `jagt.yml` lacks, or one the task holds
- **THEN** it is refused naming the keys there are, and nothing is recorded
#### Scenario: Outside a question
- **WHEN** `needsProject` comes with any other outcome **THEN** it is refused as a violation of `outcome`

### Requirement: A request says why
`update_agent_status` and `initialize_task` SHALL require `why`, one sentence of at most 120 characters, kept on the
step the call writes; missing or longer, the call is refused as `validation` naming `why` and 120.
#### Scenario: A reason too long
- **WHEN** a session reports with a `why` of 121 characters **THEN** it is refused as `validation` naming `why` and 120, and nothing moves

### Requirement: A session names the checks nobody ran
`update_agent_status` SHALL take `unverified`: the checks nobody ran before shipping, a local one blocked and no pipeline covering it. `[]` clears
the list and an absent field leaves it. jagt SHALL keep it in the task's checks, a reset included. A green pipeline read on the head or a live deploy
ends it. The card's status tip SHALL list it.
#### Scenario: A session ships past a blocked check
- **WHEN** a session reports `CI_POLLING` with `unverified: [integrationTest]` and no pipeline covers it
- **THEN** the task carries `integrationTest` and its card's status tip reads `not verified: integrationTest`
#### Scenario: The list is cleared or left
- **WHEN** a later report sends `unverified: []`, or leaves the field out **THEN** the task carries none, or the list as it was

### Requirement: A project's required checks leave output
`projects.<p>.requiredChecks` SHALL name the checks of a project that must leave output; empty by default. A verify run whose output lacks a listed
name SHALL be refused at `VERIFYING` as a failed check naming the check and the project. A project listing one with no `verifyCommand` SHALL be
refused the same way. A `ship` SHALL be refused naming the check while the task's `unverified` list names one the project lists.
#### Scenario: A verify run left no output of a required check
- **WHEN** a project lists `requiredChecks: [e2e]` and its verify run exits 0 with no `e2e` in its output
- **THEN** the round goes back to the session as a failed check naming `e2e` and the project, and the hand-back does not reach you
#### Scenario: A required check with no verify command
- **WHEN** a project lists `requiredChecks: [e2e]` and sets no `verifyCommand` **THEN** a hand-back is refused as a failed check naming `e2e`
#### Scenario: A required check left output
- **WHEN** a verify run exits 0 and its output names every listed check **THEN** the round is verified
#### Scenario: A ship past a required check
- **WHEN** `e2e` is in a task's `unverified` list and the project's `requiredChecks` **THEN** `ship` is refused naming `e2e`, relaying nothing
#### Scenario: Nothing listed
- **WHEN** a project lists no `requiredChecks` **THEN** its hand-back and ship behave as before

## ADDED Requirements
### Requirement: A tool is declared one way
`McpToolRegistry` SHALL have one way to declare a tool: a message class and its schema rendered for the caller.
#### Scenario: A tool skipping validation
- **WHEN** a tool is declared without a message class and its schema **THEN** it does not compile
