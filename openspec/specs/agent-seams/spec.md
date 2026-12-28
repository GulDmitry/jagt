# agent-seams Specification

## Purpose
Holds which model and agent CLI a session or a read runs on; read it before adding a model, a CLI or a local endpoint.

## Requirements

### Requirement: OpenCode may run the agents
`orchestrator.agent.cli: opencode` SHALL run every session on OpenCode, reaching jagt as a remote MCP server carrying the
task's worktree as its caller. Its config SHALL be jagt's own; the project's `opencode.json` neither replaces nor feeds it.
`orchestrator.opencode.endpoint` and `model`, when set, SHALL be the sessions' model; blank, the user's own OpenCode config
chooses. Startup SHALL refuse it with `agent.sandbox.enabled`, an endpoint that is no http(s) address, or one without a
model.

#### Scenario: A local model
- **WHEN** `endpoint` and `model` are set under `orchestrator.opencode`
- **THEN** each session starts on that model

#### Scenario: A plan
- **WHEN** a task starts in plan mode
- **THEN** its session starts on OpenCode's plan agent

#### Scenario: A sandbox
- **WHEN** `agent.cli` is `opencode` and `agent.sandbox.enabled` is true
- **THEN** the start is refused, naming the key

### Requirement: A read that needs no tool may ask a local model
Where `orchestrator.assistant.local.endpoint` is set, a read of a kind in `orchestrator.assistant.local.kinds`
(`COMMAND_MAP` unless set) SHALL go to that OpenAI-compatible endpoint. The read's schema is sent as its response format.
A local read that fails, times out or answers outside the schema SHALL be asked of the cloud once, and a WARN says why.
With no endpoint set every read goes to the cloud.

#### Scenario: A local model is configured
- **WHEN** an endpoint is set and the operator types a request jagt maps onto a command
- **THEN** the read goes to the endpoint and its answer is the mapping

#### Scenario: The endpoint fails or is too slow
- **WHEN** the endpoint refuses the connection, answers with an error or outlasts `timeout`
- **THEN** the cloud read answers the request and a WARN line names the cause

#### Scenario: A kind that is not listed
- **WHEN** a read of a kind outside `kinds` is asked
- **THEN** it goes to the cloud

#### Scenario: A misconfigured local model
- **WHEN** the endpoint is set and `model` is blank, the endpoint is not http(s), or `kinds` lists a kind that reads tools, such as `TICKET_READ`
- **THEN** the start is refused naming `orchestrator.assistant.local.model`, `.endpoint` or `.kinds`

### Requirement: A role may read on OpenCode
`orchestrator.opencode.reads` SHALL map a role id (or `master`, the round reads) to the model its read runs on, a blank
value meaning `orchestrator.opencode.model`. A role not named reads as before. Startup SHALL refuse a key that is neither
`master` nor an installed role, `reads` without `orchestrator.opencode.endpoint`, and a role resolving to no model.
It SHALL also refuse the binary missing from PATH wherever a read or the sessions run on OpenCode.

#### Scenario: An unknown role
- **WHEN** `reads` names `qaa` and no installed role has that id
- **THEN** the start is refused, naming `orchestrator.opencode.reads`

#### Scenario: Reads without an endpoint
- **WHEN** `reads` names `acceptance` and `endpoint` is blank
- **THEN** the start is refused, naming `orchestrator.opencode.endpoint`, so no read falls to the user's own provider

#### Scenario: A role with no model
- **WHEN** `reads` names `master` with a blank value and `model` is blank
- **THEN** the start is refused, naming `orchestrator.opencode.reads`

#### Scenario: A role reads on the endpoint
- **WHEN** `reads` is `{acceptance: qwen-4b}` with an endpoint set
- **THEN** the start is accepted while the sessions stay on the default agent CLI

### Requirement: A read named under reads runs on OpenCode
A role named under `orchestrator.opencode.reads` SHALL have its read run as `opencode run` on the endpoint, on its model.
The acceptance checker read follows the role's declared tools, `master` names the round reads, and a role not named reads on `claude -p`.

#### Scenario: A named role
- **WHEN** `reads` names `acceptance` and ABC-42's acceptance check opens
- **THEN** the read runs on OpenCode on the model named for `acceptance`
- **AND** a fenced JSON answer is read as the check's verdict

#### Scenario: A role not named
- **WHEN** `reads` does not name `master`
- **THEN** the round reads run on `claude -p`

### Requirement: A read on OpenCode is held to its role's scope
A read SHALL be offered `read`, `grep`, `glob`, `bash` and, where the role fetches, `webfetch`, and no MCP server.
Its permissions SHALL deny every command first, allow the programs of the read table, deny the fenced file, and deny any redirect last.
Every call SHALL first go to jagt's read gate through a plugin written beside `state.json` at each start.
A refused call or an unreachable gate denies the call, and the model retries.

#### Scenario: A call outside the scope
- **WHEN** a read's `git log > f` is put to the gate, or its `touch b.txt` was denied by the permissions
- **THEN** the call does not run, and the read goes on to an answer that stands

#### Scenario: The plugin never loaded
- **WHEN** a call completed and no call reached the gate
- **THEN** the answer is discarded and the check reports that it failed
- **AND** a completed read of a file the role refuses is discarded and answers failed the same way

#### Scenario: Tokens and the breaker
- **WHEN** a read completes, or a local read fails
- **THEN** its tokens are booked whatever it answered, and the cloud's breaker stays closed

### Requirement: A local endpoint is read for its model
`orchestrator.opencode.endpoint` and `orchestrator.assistant.local.endpoint`, when set, SHALL each be read every minute
(`<endpoint>/models`); one not answering or not listing its `model` is jagt's lost reach on the board's head, not pressable.

#### Scenario: A local endpoint not serving its configured model is a lost reach until a read lists it
- **WHEN** ABC-42 runs and `assistant.local.model` is `qwen` while the endpoint lists only `other`
- **THEN** the head says `<endpoint> does not serve qwen`, no card stops, and a read listing `qwen` clears it

### Requirement: A keyed OpenCode endpoint is reached with its key
`orchestrator.opencode.apiKeyEnv` SHALL name the environment variable holding the endpoint's key, never the key. Set, the
OpenCode provider's `apiKey` SHALL reference that variable, so no file holds the key. The endpoint's `/models` read
SHALL send its value as a bearer token. Blank, the default, the endpoint SHALL be reached keyless.

#### Scenario: A keyed endpoint
- **WHEN** `apiKeyEnv` is `ABC_KEY` and `ABC_KEY` holds `k-42`
- **THEN** the session's and every read's OpenCode config names `{env:ABC_KEY}` as the provider's `apiKey`
- **AND** the endpoint's `/models` read carries `Authorization: Bearer k-42`

#### Scenario: A keyless endpoint
- **WHEN** `apiKeyEnv` is blank
- **THEN** the provider has no `apiKey` and the `/models` read carries no `Authorization`

### Requirement: A keyed local model endpoint is reached with its key
`orchestrator.assistant.local.apiKeyEnv` SHALL name the environment variable holding the local endpoint's key, never the
key. Set, every chat completion and the `/models` read SHALL send its value as a bearer token. Blank, the default, the
endpoint SHALL be reached keyless.

#### Scenario: A keyed local endpoint
- **WHEN** `assistant.local.apiKeyEnv` is `ABC_KEY` and `ABC_KEY` holds `k-42`
- **THEN** a read sent to the endpoint and its `/models` read carry `Authorization: Bearer k-42`

#### Scenario: A keyless local endpoint
- **WHEN** `assistant.local.apiKeyEnv` is blank
- **THEN** a read sent to the endpoint carries no `Authorization`

### Requirement: A refused read is no failure
A Master read SHALL report `failure` only for a fact it could not read at all.
A read the fence refuses, or one another read replaced, SHALL NOT be a failure; `review_replies.md` is fenced.
A review run SHALL allow the read-only commands of the read table in the task's worktree, never their writing forms.
#### Scenario: Another read gave the same fact
- **WHEN** the Master's read of ABC-42's `plan.md` is refused and another read gives the same fact
- **THEN** its decision stands and `failure` is blank
#### Scenario: The answer meets the fenced file
- **WHEN** the Master answers a question and `review_replies.md` is fenced
- **THEN** it decides from the code and the question
#### Scenario: A read-only command
- **WHEN** a Master review runs `grep` or `git ls-tree` in the task's worktree
- **THEN** it is allowed; `find -exec` and `rg --pre` are refused
#### Scenario: A writing verb behind git -C
- **WHEN** a review runs `git -C <dir> push`, `commit`, `reset`, `merge`, `add`, `branch -D`, `tag` or `rebase`
- **THEN** it is refused
#### Scenario: A config behind git -C
- **WHEN** a review runs `git -C <dir> -c diff.external=x diff`
- **THEN** it is refused
#### Scenario: A redirect into a file
- **WHEN** a review redirects a read's output into a file
- **THEN** it is refused
#### Scenario: A read behind git -C
- **WHEN** a review runs `git -C <dir> log` or `git -C <dir> diff`
- **THEN** it is allowed

### Requirement: The ticket read names the criteria field
Where `tracker.criteriaField` is set, the ticket read and the Master's prompts SHALL name that tracker field
as holding the acceptance criteria.
#### Scenario: Criteria sit in a custom field
- **WHEN** ABC-42's criteria sit in the field `tracker.criteriaField` names
- **THEN** the ticket read's prompt names the field, so the ticket text holds the criteria

### Requirement: A read runs one parsed command the table names
A read's shell line SHALL be parsed once (`protocol/CommandLine`) and run only as one simple command: an unquoted redirect, substitution,
expansion, newline or open quote, and a line joining commands, SHALL be refused. `port/assistant/ReadVerbs` SHALL be the one table of
program, subcommand and options; a word no row names SHALL be refused.
`git -C <dir>` SHALL check the directory as a path and the next word against the table.
#### Scenario: A shape no row names
- **WHEN** a read runs `git log > f`, `git log; ls`, `git -C <dir> push`, `git -c x=y log` or `./gradlew test`
- **THEN** jagt's read gate refuses it, whichever driver runs the read
#### Scenario: A quoted operator
- **WHEN** a read runs `git log --no-ext-diff --no-textconv --grep='a; b'`
- **THEN** it is allowed: the quoted text is one word
#### Scenario: Combined short flags
- **WHEN** a read runs `grep -rn needle src` or `ls -la`, each flag in the row **THEN** it is allowed, each flag checked alone
- **WHEN** a read runs `grep -rP needle src`, one flag in no row **THEN** it is refused

### Requirement: A driver keeps no read row of its own
A driver SHALL pass the table's programs as its CLI's coarse allow and keep no row of its own (`fence-single-table`).
#### Scenario: A driver builds its allow list
- **WHEN** a driver builds the coarse allow of its CLI **THEN** it holds the programs of `ReadVerbs` and no row beside them
