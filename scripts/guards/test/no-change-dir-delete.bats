hook="$BATS_TEST_DIRNAME/../no-change-dir-delete.sh"

run_cmd() {
  printf '%s' "$1" | "$hook"
}

denies() {
  run run_cmd "$1"
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:* ]]
}

passes() {
  run run_cmd "$1"
  [ "$status" -eq 0 ]
  [ -z "$output" ]
}

for cmd in \
  "rm -rf openspec/changes/jagt-716" \
  "rm -r openspec/changes/jagt-716/" \
  "rm -rf ./openspec/changes/jagt-708-s6/specs" \
  "rm -rf \"openspec/changes/jagt-722\"" \
  "git rm -r openspec/changes/jagt-722" \
  "git -C . rm -rf openspec/changes" \
  "cd openspec/changes && rm -rf jagt-716" \
  "rm -rf openspec/changes/archive/2026-12-21-jagt-716" \
  "sh -c 'rm -rf openspec/changes/jagt-716'" \
  "find openspec/changes -mindepth 1 -maxdepth 1 -delete"; do
  bats_test_function --description "no-change-dir-delete denies: ${cmd//[;\$\`]/#}" -- denies "$cmd"
done

for cmd in \
  "openspec archive jagt-716 --yes" \
  "openspec archive jagt-708-s6 --yes && openspec validate --specs --strict" \
  "rm -rf build/classes" \
  "rm -rf openspec/specs/old.md" \
  "git status" \
  "git commit -m 'rm -rf openspec/changes/jagt-716'" \
  "echo \"rm -rf openspec/changes/jagt-716\"" \
  "grep -rn openspec/changes docs" \
  "cat openspec/changes/jagt-716/proposal.md"; do
  bats_test_function --description "no-change-dir-delete passes: ${cmd//[;\$\`]/#}" -- passes "$cmd"
done

# bats test_tags=exit:2
@test "a multi-line command deleting a change dir is denied" {
  run run_cmd $'ls\nrm -rf openspec/changes/jagt-716'
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:* ]]
}

# bats test_tags=exit:0
@test "a heredoc body naming a deletion passes" {
  run run_cmd $'git commit -F - <<\'EOF\'\nrm -rf openspec/changes/jagt-716\nEOF'
  [ "$status" -eq 0 ]
  [ -z "$output" ]
}
