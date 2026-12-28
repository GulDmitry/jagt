hook="$BATS_TEST_DIRNAME/../bash-call.sh"

call() {
  printf '%s\n%s' "$1" "$2" | "$hook"
}

# bats test_tags=exit:0
@test "a call no guard refuses exits 0 and says nothing" {
  run call "" 'ls -la'
  [ "$status" -eq 0 ]
  [ -z "$output" ]
}

# scenario: guards/a-write-by-the-reviewer-or-by-another-agent
# bats test_tags=exit:0
@test "a write by another agent passes the read-only guard" {
  run call jagt-implementer 'git commit -m x'
  [ "$status" -eq 0 ]
}

# scenario: guards/a-write-by-the-reviewer-or-by-another-agent
# bats test_tags=exit:2
@test "a write by the reviewer is refused" {
  run call jagt-reviewer 'git commit -m x'
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:*read-only* ]] || false
}

# scenario: guards/a-call-two-guards-refuse
# bats test_tags=exit:2
@test "a call two guards refuse reports both reasons" {
  run call jagt-reviewer 'rm -rf openspec/changes/abc-42'
  [ "$status" -eq 2 ]
  [ "${#lines[@]}" -eq 2 ]
}

# scenario: guards/the-reader-is-not-built
# bats test_tags=exit:1
@test "a tree with no build of the reader exits 1 and names the build command" {
  T="$(mktemp -d)"
  mkdir -p "$T/scripts/guards/lib"
  cp "$hook" "$T/scripts/guards/bash-call.sh"
  cp "$BATS_TEST_DIRNAME/../lib/run.sh" "$T/scripts/guards/lib/run.sh"
  run sh -c "printf '\nls' | '$T/scripts/guards/bash-call.sh'"
  rm -rf "$T"
  [ "$status" -eq 1 ]
  [[ "$output" == *"./gradlew -q :guard:classes"* ]] || false
}
