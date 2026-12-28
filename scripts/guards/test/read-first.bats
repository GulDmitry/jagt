hook="$BATS_TEST_DIRNAME/../read-first.sh"

setup() {
  T="$(mktemp -d)"
  R="$T/repo"
  export TMPDIR="$T/tmp"
  mkdir -p "$TMPDIR"
  mkdir -p "$R/.claude/rules" "$R/src" "$R/other" "$T/session/subagents"
  git -C "$R" init -q
  printf -- '---\npaths:\n  - "src/**"\n---\n\nThe flow: read **[`docs/flow.md`](../../docs/flow.md#its-rule)** first.\n' >"$R/.claude/rules/flow.md"
  printf '{"type":"user"}\n' >"$T/session.jsonl"
}

teardown() {
  rm -rf "$T"
}

edit() {
  printf '%s\t%s\n' "$1" "$T/session.jsonl" | "$hook"
}

# bats test_tags=exit:2
@test "an edit a rule covers is refused, naming the doc to read, while the session has not read it" {
  run edit "$R/src/Flow.java"
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:*docs/flow.md* ]] || false
}

# bats test_tags=exit:0
@test "an edit a rule covers passes once the session read the rule's doc" {
  printf '{"name":"Read","input":{"file_path":"%s/docs/flow.md"}}\n' "$R" >>"$T/session.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 0 ]
}

@test "a read by one of the session's agents counts as read" {
  printf '{"name":"Read","input":{"file_path": "%s/docs/flow.md"}}\n' "$R" >"$T/session/subagents/agent-1.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 0 ]
}

@test "an edit no rule covers passes" {
  run edit "$R/other/notes.txt"
  [ "$status" -eq 0 ]
}

@test "an edit outside any repository passes" {
  run edit "$T/loose.txt"
  [ "$status" -eq 0 ]
}

@test "an unreadable transcript passes" {
  run sh -c "printf '%s\t%s\n' '$R/src/Flow.java' '$T/missing.jsonl' | '$hook'"
  [ "$status" -eq 0 ]
}

# bats test_tags=exit:2
@test "an edit a rule covers is refused when the session read only the first lines of the doc" {
  printf '{"name":"Read","input":{"file_path":"%s/docs/flow.md","limit":5}}\n' "$R" >>"$T/session.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 2 ]
}

# bats test_tags=exit:2
@test "a refusal says each doc is read whole, with no offset or limit" {
  run edit "$R/src/Flow.java"
  [[ "$output" == *"each whole: no offset or limit."* ]] || false
}

@test "an edit a rule covers is refused when the session read the doc from an offset" {
  printf '{"name":"Read","input":{"offset":40,"file_path":"%s/docs/flow.md"}}\n' "$R" >>"$T/session.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 2 ]
}

@test "a whole read of the doc passes though a ranged read of it came first" {
  printf '{"name":"Read","input":{"file_path":"%s/docs/flow.md","limit":5}}\n' "$R" >>"$T/session.jsonl"
  printf '{"name":"Read","input":{"file_path":"%s/docs/flow.md"}}\n' "$R" >>"$T/session.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 0 ]
}

@test "two reads on one transcript line count by their own input" {
  printf '{"content":[{"name":"Read","input":{"file_path":"%s/docs/flow.md","limit":5}},{"name":"Read","input":{"file_path":"%s/docs/other.md"}}]}\n' "$R" "$R" >>"$T/session.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 2 ]
}

worktree() {
  W="$R/.claude/worktrees/agent-x"
  mkdir -p "$W/.claude/rules" "$W/src"
  git -C "$W" init -q
  cp "$R/.claude/rules/flow.md" "$W/.claude/rules/flow.md"
}

# bats test_tags=exit:0
@test "an edit in a worktree passes once the session read the doc's copy in that worktree" {
  worktree
  printf '{"name":"Read","input":{"file_path":"%s/docs/flow.md"}}\n' "$W" >>"$T/session.jsonl"
  run edit "$W/src/Flow.java"
  [ "$status" -eq 0 ]
}

# bats test_tags=exit:2
@test "an edit in a worktree is refused when the session read only the main checkout's copy of the doc" {
  worktree
  printf '{"name":"Read","input":{"file_path":"%s/docs/flow.md"}}\n' "$R" >>"$T/session.jsonl"
  run edit "$W/src/Flow.java"
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:*docs/flow.md* ]] || false
}

# bats test_tags=exit:2
@test "an edit in a worktree is refused when the session read no copy of the doc" {
  worktree
  run edit "$W/src/Flow.java"
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:*docs/flow.md* ]] || false
}

# bats test_tags=exit:0
@test "an edit of a backlog file passes though a rule covers it and its doc is unread" {
  printf -- '---\npaths:\n  - "backlog/**"\n---\n\nRead **[`docs/flow.md`](../../docs/flow.md)** first.\n' >"$R/.claude/rules/backlog.md"
  mkdir -p "$R/backlog"
  run edit "$R/backlog/task.md"
  [ "$status" -eq 0 ]
}

now() {
  perl -MTime::HiRes=time -e 'printf "%d\n", time * 1000'
}

# scenario: guards/a-repeat-edit-under-a-huge-log
# bats test_tags=exit:0
@test "a repeat edit with a 500 MB transcript is answered under 2 s" {
  yes "{\"type\":\"user\",\"text\":\"$(head -c 4000 /dev/zero | tr '\0' x)\"}" | head -c 500000000 >"$T/session.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 2 ]
  printf '{"name":"Read","input":{"file_path":"%s/docs/flow.md"}}\n' "$R" >>"$T/session.jsonl"
  start=$(now)
  run edit "$R/src/Flow.java"
  elapsed=$(($(now) - start))
  [ "$status" -eq 0 ]
  [ "$elapsed" -lt 2000 ]
  start=$(now)
  run edit "$R/src/Flow.java"
  elapsed=$(($(now) - start))
  [ "$status" -eq 0 ]
  [ "$elapsed" -lt 2000 ]
}

@test "a read written in two halves counts once its line is complete" {
  printf '{"name":"Read","input":{"file_path":"%s/docs/fl' "$R" >>"$T/session.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 2 ]
  printf 'ow.md"}}\n' >>"$T/session.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 0 ]
}

# bats test_tags=exit:2
@test "an edit in a worktree is refused naming the absolute path of the doc in that worktree" {
  worktree
  printf '{"name":"Read","input":{"file_path":"%s/docs/flow.md"}}\n' "$R" >>"$T/session.jsonl"
  run edit "$W/src/Flow.java"
  [ "$status" -eq 2 ]
  [[ "$output" == *"Read first: /"*"/.claude/worktrees/agent-x/docs/flow.md "* ]] || false
}

# bats test_tags=exit:2
@test "an edit is refused when the session only edited or wrote the doc" {
  printf '{"name":"Edit","input":{"file_path":"%s/docs/flow.md","old_string":"a","new_string":"b"}}\n' "$R" >>"$T/session.jsonl"
  printf '{"name":"Write","input":{"file_path":"%s/docs/flow.md","content":"c"}}\n' "$R" >>"$T/session.jsonl"
  run edit "$R/src/Flow.java"
  [ "$status" -eq 2 ]
}
