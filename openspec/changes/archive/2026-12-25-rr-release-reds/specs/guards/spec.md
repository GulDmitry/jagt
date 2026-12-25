## REMOVED Requirements

### Requirement: A shell write to a tracked file is refused
**Reason**: over 500 characters; split into two requirements that keep every scenario.

## ADDED Requirements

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
