## ADDED Requirements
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

### Requirement: A shell write to a tracked file is refused
`no-shell-write-to-tracked` SHALL refuse a Bash call writing a file git tracks.
The write is a redirect, `tee`, `cp`, `mv`, `sed -i`, `perl -i`, `dd of=`, `curl -o` or a Python write; a path in a variable counts.
A heredoc body and quoted text SHALL be data, never a command.
#### Scenario: A redirect onto a tracked file
- **WHEN** the line is `echo hi > docs/a.md`, `sed -i '' s/a/b/ docs/a.md` or `f=docs/a.md; echo hi > "$f"` **THEN** refused, naming the file
#### Scenario: A heredoc body is data
- **WHEN** the line is `cat <<'EOF' > docs/a.md` and its body holds `x > scratch.txt` **THEN** refused for `docs/a.md` alone
#### Scenario: A write to an untracked file
- **WHEN** the line writes `scratch.txt` or `/dev/null`, or reads `docs/a.md` **THEN** it passes

## MODIFIED Requirements
### Requirement: An edit waits for a whole read of its rule's doc
`scripts/guards/read-first.sh` SHALL refuse an edit of a file a rule pointer covers until the session has read its doc whole.
A read by one of the session's agents counts. A Read with `offset` or `limit` does not.
A read counts in the tree of the edited file alone: a worktree's doc and the checkout's doc are two docs.
The guard SHALL read only the session's own logs, and only the bytes added since its last check.
So an edit costs the same whatever a log weighs.
#### Scenario: A session read the first lines
- **WHEN** the session's only Read of the doc has `limit: 5` **THEN** the edit is refused, naming the doc
#### Scenario: A session read the whole doc
- **WHEN** the session has one Read of the doc with no `offset` and no `limit` **THEN** the edit passes
#### Scenario: A read in another tree
- **WHEN** the session read the doc in the checkout and edits a file of its worktree **THEN** the edit is refused, naming the worktree's doc
#### Scenario: A read in the edited file's own tree
- **WHEN** the session read the doc in the worktree it edits, by any path spelling of that tree **THEN** the edit passes
#### Scenario: A repeat edit under a huge log
- **WHEN** an agent edits again with a 500 MB session log present **THEN** the guard answers in under 300 ms
