hook="$BATS_TEST_DIRNAME/../no-shell-write-to-tracked.sh"

setup() {
  T="$(mktemp -d)"
  git -C "$T" init -q
  mkdir -p "$T/docs"
  printf a >"$T/docs/a.md"
  git -C "$T" add docs/a.md
  cd "$T"
}

teardown() {
  rm -rf "$T"
}

run_cmd() {
  printf '%s' "$1" | "$hook"
}

# scenario: guards/a-redirect-onto-a-tracked-file
# bats test_tags=exit:2
@test "a redirect onto a tracked file is denied, naming the file" {
  run run_cmd 'echo hi > docs/a.md'
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:*docs/a.md* ]] || false
}

# scenario: guards/a-redirect-onto-a-tracked-file
# bats test_tags=exit:2
@test "tee, sed -i, cp and a variable naming a tracked file are denied" {
  for cmd in \
    'echo hi | tee docs/a.md' \
    "sed -i '' s/a/b/ docs/a.md" \
    'cp scratch.txt docs/a.md' \
    'f=docs/a.md; echo hi > "$f"'; do
    run run_cmd "$cmd"
    [ "$status" -eq 2 ]
  done
}

# scenario: guards/a-heredoc-body-is-data
# bats test_tags=exit:2
@test "a heredoc written into a tracked file is denied" {
  run run_cmd $'cat <<\'EOF\' > docs/a.md\nbody > scratch.txt\nEOF'
  [ "$status" -eq 2 ]
}

# scenario: guards/a-write-to-an-untracked-file
# bats test_tags=exit:0
@test "a write to an untracked file, to /dev/null or a read of a tracked file passes" {
  for cmd in 'echo hi > scratch.txt' 'echo hi > /dev/null' 'cat docs/a.md' 'git checkout docs/a.md'; do
    run run_cmd "$cmd"
    [ "$status" -eq 0 ]
    [ -z "$output" ]
  done
}
