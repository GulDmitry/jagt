run_guard() {
  printf '%s' "$2" | "$BATS_TEST_DIRNAME/../lib/run.sh" "$1"
}

# bats test_tags=exit:0
@test "a guard that finds nothing to refuse exits 0 and says nothing" {
  run run_guard no-poll-loop 'sleep 5'
  [ "$status" -eq 0 ]
  [ -z "$output" ]
}

# bats test_tags=exit:2
@test "a guard that refuses exits 2 with its reason" {
  run run_guard no-change-dir-delete 'rm -rf openspec/changes/abc-42'
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:* ]] || false
}

# bats test_tags=exit:1
@test "a guard that is not named exits 1, never 2" {
  run run_guard no-such-guard 'ls'
  [ "$status" -eq 1 ]
}

# scenario: guards/the-reader-is-not-built
# bats test_tags=exit:1
@test "a tree with no build of the reader exits 1 and names the build command" {
  T="$(mktemp -d)"
  mkdir -p "$T/scripts/guards/lib"
  cp "$BATS_TEST_DIRNAME/../lib/run.sh" "$T/scripts/guards/lib/run.sh"
  run sh -c "printf ls | '$T/scripts/guards/lib/run.sh' no-poll-loop"
  rm -rf "$T"
  [ "$status" -eq 1 ]
  [[ "$output" == *"./gradlew -q :guard:classes"* ]] || false
}
