settings="$BATS_TEST_DIRNAME/../../../.claude/settings.json"

hook_for() {
  jq -r --arg g "$1" '.hooks.PreToolUse[].hooks[].command | select(contains($g))' "$settings"
}

run_hook() {
  jq -n --arg a "$2" --arg c "$3" '{tool_name:"Bash",agent_type:$a,tool_input:{command:$c}}' | sh -c "$(hook_for "$1")"
}

@test "every guard event has exactly one settings entry" {
  for g in bash-call read-first; do
    [ "$(hook_for "$g" | wc -l)" -eq 1 ]
  done
}

@test "the Bash event's guards run only through the one call script" {
  for g in no-poll-loop no-shared-kill no-change-dir-delete no-shell-write-to-tracked reviewer-read-only; do
    [ "$(hook_for "$g" | wc -l)" -eq 0 ]
  done
}

@test "the poll guard refuses a polling loop from the payload's command" {
  cd "$BATS_TEST_DIRNAME"
  run run_hook bash-call "" "while true; do sleep 1; done"
  [ "$status" -eq 2 ]
}

@test "the read-only guard refuses a write by the reviewer agent" {
  cd "$BATS_TEST_DIRNAME"
  run run_hook bash-call jagt-reviewer "rm -rf build"
  [ "$status" -eq 2 ]
}

@test "the read-only guard passes a write by another agent" {
  cd "$BATS_TEST_DIRNAME"
  run run_hook bash-call jagt-implementer "rm -rf build"
  [ "$status" -eq 0 ]
}

@test "no guard strips quoted strings line by line, so a quote spanning lines hides nothing" {
  run grep -lE 'sed .*\[\^\\?"\]\*' "$BATS_TEST_DIRNAME"/../*.sh
  [ "$status" -eq 1 ]
}
