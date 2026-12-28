# guards Specification
## Purpose
Holds what a refusal leaves on its task, what each guard stops and where a session may write; read it before changing a guard.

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
A read by an agent of the session counts; a Read with `offset` or `limit` does not, nor does an Edit or Write.
A read counts in the edited file's tree alone; the refusal names the doc by its absolute path there.
The guard SHALL read only the session's own logs, and only the bytes added since its last check.
#### Scenario: A session read the first lines
- **WHEN** the session's only Read of the doc has `limit: 5` **THEN** the edit is refused, naming the doc
#### Scenario: A session read the whole doc
- **WHEN** the session has one Read of the doc with no `offset` and no `limit` **THEN** the edit passes
#### Scenario: A read in another tree
- **WHEN** the session read the doc in the checkout and edits a file of its worktree **THEN** the edit is refused, naming the worktree's doc
#### Scenario: A read in the tree of the edited file
- **WHEN** the session read the doc in the worktree it edits, by any path spelling of that tree **THEN** the edit passes
#### Scenario: An edit of the doc is no read
- **WHEN** the session only edited or wrote the doc **THEN** the edit is refused
#### Scenario: A repeat edit under a huge log
- **WHEN** an agent edits again with a 500 MB session log present **THEN** the guard answers in under 2 s, JVM start included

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

### Requirement: A guard script is a launcher over the guard module
Each script under `scripts/guards` SHALL run the `guard` module's reader and parse no command text itself.
The reader SHALL read a quote, a heredoc body and a substitution as the shell reads them.
The launcher SHALL run the classes of this tree's build, else the main checkout's.
Unbuilt, it SHALL exit 1 naming `./gradlew -q :guard:classes`, and the call is not stopped.
A guard that cannot run SHALL exit 1 after one `guard failed` line naming the guard as `rule` and the `cause`.
#### Scenario: A redirect inside quotes is data
- **WHEN** the line is `echo 'a; rm x' "b | c" d\ e` **THEN** the reader holds one command with the three quoted words
#### Scenario: A substitution in front of an operand hides nothing
- **WHEN** the line is `rm -rf $(pwd) openspec/changes/abc-42` **THEN** the reader holds `pwd` and `rm -rf openspec/changes/abc-42`
#### Scenario: A guard that cannot run names itself
- **WHEN** the script is given the name `no-such-guard` **THEN** stderr holds `guard failed rule=no-such-guard cause=no such guard` and the exit is 1
#### Scenario: The reader is not built
- **WHEN** a tree and the main checkout hold no build of `guard` **THEN** the launcher exits 1 naming `./gradlew -q :guard:classes`

### Requirement: One bash-call event judges a Bash call by every Bash guard
`scripts/guards/bash-call.sh` SHALL judge one Bash call by every Bash guard in one JVM and report each refusal on its own line.
The reviewer's read-only guard SHALL judge the agent `jagt-reviewer` alone.
#### Scenario: A write by the reviewer or by another agent
- **WHEN** `git commit -m x` is run by `jagt-reviewer` **THEN** it is refused as read-only; by `jagt-implementer` it passes
#### Scenario: A call two guards refuse
- **WHEN** `jagt-reviewer` runs `rm -rf openspec/changes/abc-42` **THEN** one refusal names the read-only rule and one names `openspec`

### Requirement: A shell write into the tracked tree is refused
`no-shell-write-to-tracked` SHALL refuse a Bash call writing a file git tracks, or creating a file in a folder that holds one.
A folder holds one when a tracked file lies at any depth below it; the repository root never counts.
A path git ignores and a path outside the repository SHALL pass.
#### Scenario: A redirect onto a tracked file
- **WHEN** the line is `echo hi > docs/a.md`, `sed -i '' s/a/b/ docs/a.md` or `f=docs/a.md; echo hi > "$f"` **THEN** refused, naming the file
#### Scenario: A write to an untracked file
- **WHEN** the line writes `scratch.txt` or `/dev/null`, or reads `docs/a.md` **THEN** it passes
#### Scenario: A new file beside tracked files
- **WHEN** `docs/` holds a tracked file and the line is `echo hi > docs/new.md` **THEN** refused, naming the file
- **WHEN** the line is `python3 -c "open('docs/deep/new.md', 'w')"` **THEN** refused as well
#### Scenario: A write that leaves the tracked tree
- **WHEN** the line writes a path git ignores or a file outside the repository **THEN** it passes
- **WHEN** the line writes a file at the repository root or in a folder with no tracked file **THEN** it passes

### Requirement: A shell write is read as the shell reads it
The write is a redirect, `tee`, `cp`, `mv`, `sed -i`, `perl -i`, `dd of=`, `curl -o` or a Python write; a path in a variable counts.
A relative target after `cd` is read from that folder.
A heredoc body and quoted text SHALL be data, never a command.
#### Scenario: A heredoc body is data
- **WHEN** the line is `cat <<'EOF' > docs/a.md` and its body holds `x > scratch.txt` **THEN** refused for `docs/a.md` alone
#### Scenario: A Python write in another spelling
- **WHEN** the call is `open('docs/a.md', mode='w')`, `open('docs/a.md', 'r+')` or `Path('docs/a.md').open('w')` **THEN** refused
- **WHEN** the path is joined: `os.path.join('docs', 'a.md')` or `Path('docs') / 'a.md'` **THEN** refused
- **WHEN** the call is `shutil.copy('x', 'docs/a.md')` or `os.rename('x', 'docs/a.md')` **THEN** refused
- **WHEN** the program is `python3.12`, or the path is `sys.argv[1]` and the operand is `docs/a.md` **THEN** refused
- **WHEN** the line opens `docs/a.md` for reading only **THEN** it passes
#### Scenario: A write after cd
- **WHEN** the line is `cd docs && echo hi > a.md` **THEN** refused for `docs/a.md`; `cd docs && echo hi > ../scratch.txt` passes

### Requirement: A deletion under openspec/changes is refused from any working directory
`no-change-dir-delete` SHALL refuse `rm`, `rmdir`, `git rm` and `find -delete` of a path under `openspec/changes`,
spelled in full or relative to a `cd` or `pushd` into it.
A change leaves the folder only by `openspec archive`. A deletion elsewhere, `../specs/x` from inside the folder included, and quoted text SHALL pass.
#### Scenario: A deletion after cd
- **WHEN** the line is `cd openspec/changes && rm -rf abc-42` or `cd openspec/changes && find abc-42 -delete` **THEN** refused
- **WHEN** the line is `cd docs && rm -rf abc-42` or `cd openspec/changes && rm -rf ../specs/x` **THEN** it passes
#### Scenario: A deletion by full path
- **WHEN** the line is `find openspec/changes -delete` or `git rm -r openspec/changes/abc-42` **THEN** refused; `find openspec/changes -name x` passes
