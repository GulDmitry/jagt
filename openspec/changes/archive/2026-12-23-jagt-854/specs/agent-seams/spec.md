## ADDED Requirements

### Requirement: A read runs one parsed command the table names
A read's shell line SHALL be parsed once (`protocol/CommandLine`) and run only as one simple command: an unquoted redirect, substitution,
expansion, newline or open quote, and a line joining commands, SHALL be refused. `port/assistant/ReadVerbs` SHALL be the one table of
program, subcommand and options; a word no row names SHALL be refused. `git -C <dir>` SHALL check the directory as a path and the next word against the table.
A driver SHALL pass the table's programs as its CLI's coarse allow and keep no row of its own (`fence-single-table`).
#### Scenario: A shape no row names
- **WHEN** a read runs `git log > f`, `git log; ls`, `git -C <dir> push`, `git -c x=y log` or `./gradlew test`
- **THEN** jagt's read gate refuses it, whichever driver runs the read
#### Scenario: A quoted operator
- **WHEN** a read runs `git log --no-ext-diff --no-textconv --grep='a; b'`
- **THEN** it is allowed: the quoted text is one word
#### Scenario: Combined short flags
- **WHEN** a read runs `grep -rn needle src` or `ls -la`, each flag in the row **THEN** it is allowed, each flag checked alone
- **WHEN** a read runs `grep -rP needle src`, one flag in no row **THEN** it is refused

## MODIFIED Requirements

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
