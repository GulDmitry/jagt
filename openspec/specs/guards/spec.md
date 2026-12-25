# guards Specification

## Purpose
Holds what a refusal leaves on its task and how its logs stay bounded; read it before changing a guard or a log's roll.

## Requirements

### Requirement: A refusal is counted on its task
A session line `ToolGate` refuses and a report `ReportRules.refusedReport` refuses SHALL each add one to the task's
`refusals`, per `task/stop/RefusalKind`. `finished.jsonl` SHALL carry the count, and `finished` SHALL sum it per kind.

#### Scenario: A push to another branch
- **WHEN** ABC-42's session runs `git push origin dev`
- **THEN** it is refused, and ABC-42's `refusals` count one `session line`

#### Scenario: The finished report
- **WHEN** the human runs `finished`
- **THEN** its last line sums the refusals of every finished task per kind

### Requirement: The press log rolls at one megabyte
`interactions.jsonl` past 1 MB SHALL roll into one `interactions.jsonl.1`, replacing the last; the page holds at most
200 unsent presses.

#### Scenario: A long week of presses
- **WHEN** a batch takes the log past 1 MB
- **THEN** it becomes `interactions.jsonl.1`, the older `.1` is gone, and the next press starts a new file

### Requirement: A log keeps one archive and a headless read none
`jagt-backend.log` and `jagt-master.log` SHALL roll at 10 MB into one `.1`, replacing the last. At each start the previous `.1`
SHALL become `<log>.<UTC yyyy-MM-dd-HHmmss>` and the log `.1`; dated archives SHALL be deleted past 14 days, then oldest first
past 200 MB in total. A headless read SHALL keep no transcript (`--no-session-persistence`); a session's own transcripts are
bounded by its agent CLI.

#### Scenario: A long run
- **WHEN** the Master's log passes 10 MB
- **THEN** it becomes `jagt-master.log.1` and the Master's feed on the board is not touched

#### Scenario: A headless read ends
- **WHEN** a ticket read returns
- **THEN** nothing it said is left under the agent CLI's transcripts

### Requirement: A session writes only inside its task
When `orchestrator.agent.sandbox.enabled` is `true`, a session's shell SHALL write only in the task's worktrees
and the git directories they commit to.
It MAY also write `/tmp`, the user's temp directory, the build and cluster tools' own directories and `orchestrator.agent.sandbox.allowWrite`
(`WorktreeSandbox`). A command needing more SHALL ask the human through the agent CLI's own prompt.
By default the sandbox SHALL be off and a session SHALL reach every host.

#### Scenario: Default
- **WHEN** `sandbox.enabled` is unset
- **THEN** a session's Gradle reaches Maven Central
- **AND** a session writes wherever the agent CLI's own rules let it

#### Scenario: A write outside the task
- **WHEN** `sandbox.enabled` is `true` and ABC-42's session runs `rm -rf ~/other-project`
- **THEN** the OS refuses it

#### Scenario: A test mocking through an agent
- **WHEN** `sandbox.enabled` is `true` and a test in the session or in jagt's check attaches an agent to its own JVM
- **THEN** it attaches: the JVM's attach socket lies in the user's temp directory, which the sandbox lets it write

#### Scenario: A remote over ssh
- **WHEN** `sandbox.enabled` is `true` and the session runs `git push` or a command `sandbox.excludedCommands` names
- **THEN** it runs outside the sandbox: Claude's sandbox carries the web alone

#### Scenario: The human widens it
- **WHEN** `sandbox.enabled` is `true` and the session asks to run a command outside the sandbox
- **THEN** the card waits on the human, who allows it in the session's window

#### Scenario: A session cuts its own worktree
- **WHEN** ABC-42's session runs `git -C ~/repos/other worktree add /wt/other -b ABC-42 origin/release`
- **THEN** `ToolGate` refuses it, naming `update_agent_status` with `outcome=question` and `needsProject`
- **AND** `git worktree list` is still allowed

#### Scenario: Linux without the sandbox's tools
- **WHEN** jagt starts on Linux with Claude, `sandbox.enabled` `true`, and `bwrap` or `socat` missing
- **THEN** the start is refused, naming the packages and `sandbox.enabled: false`

### Requirement: The finished log packs its older half
`finished.jsonl` past 10 MB SHALL pack its older half beside it as `finished-<stamp>.jsonl.gz`; the newer half stays where
every reader looks.

#### Scenario: The finished log passes its ceiling
- **WHEN** `done` appends a line past 10 MB
- **THEN** the older half is packed beside it and the `finished` report names the archive
- **AND** an intake still sees the newer half's ids

### Requirement: A done leaves one snapshot
Each `done` SHALL write `archive/<yyMMdd-HHmmss>-<task>/` beside `state.json`: the task's documents and `finished.json`,
the pretty-printed finished record, which holds `usage`, `agentUsage` and the paths of the session logs as `transcripts`.
A document past 10 MB SHALL NOT be copied; `<name>.not-kept` names its size.
A failure writing a snapshot is logged and never refuses `done`.

#### Scenario: A task done twice in one day
- **WHEN** ABC-42 is done at 09:00 and again at 15:00 the same day
- **THEN** `archive/` holds `<day>-090000-ABC-42` and `<day>-150000-ABC-42`, each with its own documents

#### Scenario: A finished record with its budgets
- **WHEN** a task with its own usage and agent-session usage is done
- **THEN** its snapshot holds its documents and a `finished.json` carrying its id, `usage`, `agentUsage` and `transcripts`

#### Scenario: A runaway document
- **WHEN** a finished task's `plan.md` is 12 MB
- **THEN** its snapshot holds `plan.md.not-kept` instead

### Requirement: The archive is bounded by bytes
After each snapshot, while `archive/` holds more than `archive.maxMegabytes` of `jagt.yml` (default 20), the oldest entry
by name SHALL be deleted, an older `archive-*.zip` first. The snapshot just written is never deleted.
Where `archive.retentionDays` is set, an entry younger than that many days SHALL be spared and the next one judged.
Spared entries SHALL stay even past the bound, with one ERROR line `archive bound unmet` and one reach mark on the board's head.

#### Scenario: The archive passes its budget
- **WHEN** a snapshot takes `archive/` past `archive.maxMegabytes`
- **THEN** the oldest entries are deleted until it fits, and the newest snapshot stays

#### Scenario: An entry inside its retention
- **WHEN** a snapshot takes `archive/` past `archive.maxMegabytes`, retention is 30 days and the oldest entry is 8 days old
- **THEN** that entry stays and the next older one in the order is judged

#### Scenario: An entry past its retention
- **WHEN** a snapshot takes `archive/` past `archive.maxMegabytes`, retention is 30 days and the oldest entry is 90 days old
- **THEN** that entry is deleted

#### Scenario: Retention and the bound cannot both hold
- **WHEN** every entry but the newest is inside its retention and `archive/` is still past `archive.maxMegabytes`
- **THEN** no entry is deleted, one ERROR line is logged and the head carries one mark that ends once `archive/` fits

### Requirement: A session never waits in a loop
`ToolGate` SHALL refuse a shell line holding an `until`, `while` or `for` loop whose body runs `sleep`, and `watch`,
whatever bounds the loop: a wait that polls can outlive its limit. The refusal names the bounded forms, a background run
whose exit wakes the session and a call timeout. A loop or `sleep` only in quoted text or a heredoc body is data.

#### Scenario: A wait that polls
- **WHEN** a session's line is `until gh pr view 7; do sleep 30; done` or `watch ls`
- **THEN** refused, naming the background run and the timeout

#### Scenario: A wait that does not poll
- **WHEN** the line holds one `sleep`, a loop without `sleep`, or the loop only inside quotes
- **THEN** it passes

### Requirement: An edit waits for a whole read of its rule's doc
`scripts/guards/read-first.sh` SHALL refuse an edit of a file a rule pointer covers until the session has read its doc whole.
A read by one of the session's agents counts. A Read with `offset` or `limit` does not.
The guard SHALL read only the session's own logs, and only the bytes added since its last check.
So an edit costs the same whatever a log weighs.
#### Scenario: A session read the first lines
- **WHEN** the session's only Read of the doc has `limit: 5` **THEN** the edit is refused, naming the doc
#### Scenario: A session read the whole doc
- **WHEN** the session has one Read of the doc with no `offset` and no `limit` **THEN** the edit passes
#### Scenario: A repeat edit under a huge log
- **WHEN** an agent edits again with a 500 MB session log present **THEN** the guard answers in under 100 ms

### Requirement: A done keeps the session logs for the retention
Where `archive.retentionDays` is set, `done` SHALL copy each readable session log of the task up to 10 MB to
`transcripts/<n>-<name>` in its snapshot.
The `transcripts` of `finished.json` and of the `finished.jsonl` line SHALL name the copies.
A log past 10 MB, gone or unreadable keeps its original path; `<n>-<name>.not-kept` names the size of one past 10 MB.
Unset, no log is copied.

#### Scenario: A task done with retention set
- **WHEN** `archive.retentionDays` is 30 and ABC-42, with one session log, is done and its worktree cleaned
- **THEN** the snapshot holds `transcripts/01-<name>` and `finished.jsonl` and `finished.json` name that copy

#### Scenario: A task done with retention unset
- **WHEN** `archive.retentionDays` is unset and ABC-42 is done
- **THEN** no log is copied and `transcripts` keeps the original paths

### Requirement: A project's protected paths are refused to its sessions
`projects.<p>.protectedPaths` SHALL list globs, empty by default, of repository paths its sessions never change.
The tool gate SHALL refuse a session's file write to one (`ProtectedPaths`).
A hand-back whose diff changes one SHALL stop the task as `PROTECTED_PATH`, a human's lift clearing it.
#### Scenario: A session edits a protected path
- **WHEN** `protectedPaths: ["ci/**", ".github/CODEOWNERS"]` and a session writes `ci/lint.yml`
- **THEN** the write is refused naming the path and the key, and nothing is written
#### Scenario: A hand-back changed a protected path
- **WHEN** a hand-back's diff changes `ci/lint.yml` **THEN** the task stops as `PROTECTED_PATH`, its evidence `shop/ci/lint.yml`
- **WHEN** its changed paths are unread **THEN** it stops as well, its evidence `unread`
#### Scenario: A project protects nothing
- **WHEN** `protectedPaths` is unset **THEN** no write is refused and no hand-back stops

### Requirement: A sandbox reaches the hosts its configuration names
When `sandbox.enabled` is `true`, a session SHALL reach every host unless `sandbox.allowedDomains` lists them, and then only those.
An empty list allows none.
`sandbox.outsideAllowed` and `sandbox.weakNetwork` SHALL default to `true`; `false` closes each.
The agent CLI's driver writes the three into its own sandbox settings (`ClaudeSettingsJson`).
#### Scenario: One domain allowed
- **WHEN** `sandbox.allowedDomains` is `[repo.maven.apache.org]` and the session calls another host
- **THEN** the sandbox refuses the call and the task goes on
#### Scenario: Unset
- **WHEN** `sandbox.allowedDomains` is unset **THEN** the settings allow `*`, with both switches on
#### Scenario: Locked down
- **WHEN** both switches are `false` **THEN** the session cannot ask to run a command outside the sandbox

### Requirement: A shared stop is refused behind any wrapper
`no-shared-kill.sh` SHALL refuse a Gradle `--stop` or a `pkill` of java or gradle behind `timeout`, `env`, `VAR=`, `gradle-slot`, `nice` or `sh -c`.
#### Scenario: A stop behind a wrapper
- **WHEN** the line is `timeout 60 ./gradlew --stop` or `~/bin/gradle-slot pkill java` **THEN** refused; `~/bin/gradle-slot ./gradlew build` passes

### Requirement: A protected change stops the task once
A hand-back showing the protected change a task last stopped on, the same path in the same tree, SHALL owe no second stop.
A change of path or tree, and a path no one could read, SHALL stop it again.
#### Scenario: A protected change stops the task once
- **WHEN** a hand-back changes `ci/lint.yml`, the task is stopped and lifted, and the next hand-back shows the same change **THEN** no stop is owed
- **WHEN** the next hand-back changes the tree again or another protected path **THEN** it stops as `PROTECTED_PATH`
- **WHEN** the changed paths are unread **THEN** it stops each time
