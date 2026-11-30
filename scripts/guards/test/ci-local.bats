script="$BATS_TEST_DIRNAME/../../../orchestrator-backend/scripts/ci-local.sh"

setup() {
  repo=$(mktemp -d)
  git -C "$repo" init -q -b release
  echo a > "$repo/f"
  git -C "$repo" add f
  git -C "$repo" -c user.name=t -c user.email=t@t commit -q -m one
  cd "$repo" || return 1
}

teardown() {
  rm -rf "$repo"
}

# bats test_tags=exit:0
@test "a green suite in a tree with an uncommitted change records HEAD's committed tree" {
  echo b > f
  JAGT_CI_LOCAL_SUITE=true run "$script"
  [ "$status" -eq 0 ]
  [ "$(cat .git/ci-local.ok)" = "$(git rev-parse 'HEAD^{tree}')" ]
}

@test "a run in a tree with an uncommitted change tests HEAD's content and leaves no worktree behind" {
  echo b > f
  JAGT_CI_LOCAL_SUITE="grep -qx a f" run "$script"
  [ "$status" -eq 0 ]
  [ "$(git worktree list | wc -l)" -eq 1 ]
  [ "$(cat f)" = b ]
}

@test "every green run adds its tree to the list of recorded greens" {
  JAGT_CI_LOCAL_SUITE=true run "$script"
  echo b > f
  JAGT_CI_LOCAL_SUITE=true run "$script"
  [ "$(wc -l < .git/ci-local.greens)" -eq 2 ]
}

@test "a green run of a chosen job records nothing" {
  JAGT_CI_LOCAL_SUITE=true run "$script" heavy
  [ "$status" -eq 0 ]
  [ ! -f .git/ci-local.ok ]
}

# bats test_tags=exit:1
@test "a red suite records nothing" {
  JAGT_CI_LOCAL_SUITE=false run "$script"
  [ "$status" -eq 1 ]
  [ ! -f .git/ci-local.ok ]
}

@test "an untracked file under the build is refused before any run" {
  mkdir -p orchestrator-backend && echo x > orchestrator-backend/New.java
  JAGT_CI_LOCAL_SUITE=true run "$script"
  [ "$status" -eq 1 ]
  [ ! -f .git/ci-local.ok ]
}

# bats test_tags=exit:2
@test "an option is refused before any run, so it never records a green" {
  JAGT_CI_LOCAL_SUITE=true run "$script" --info
  [ "$status" -eq 2 ]
  [ ! -f .git/ci-local.ok ]
}

# bats test_tags=opt:-h
@test "help prints the usage and runs nothing" {
  JAGT_CI_LOCAL_SUITE=false run "$script" --help
  [ "$status" -eq 0 ]
  [[ "$output" == *"Usage: ci-local.sh"* ]]
  [ ! -f .git/ci-local.ok ]
}

@test "nightly stands for every nightly job and records nothing" {
  JAGT_CI_LOCAL_SUITE=echo run "$script" nightly
  [ "$status" -eq 0 ]
  [[ "$output" == *"nightly-stand-compose nightly-stand-kind nightly-e2e nightly-properties nightly-scan"* ]]
  [[ "$output" != *pitest* && "$output" != *stryker* ]]
  [ ! -f .git/ci-local.ok ]
}

@test "the argument-free run includes the codeql job" {
  JAGT_CI_LOCAL_SUITE=echo run "$script"
  [ "$status" -eq 0 ]
  [[ "$output" == *" audit codeql"* ]]
}

@test "push runs the jobs the diff reaches and records the tree for a push to release only" {
  JAGT_CI_JOBS_FOR="echo test audit" JAGT_CI_LOCAL_SUITE=echo run "$script" push
  [ "$status" -eq 0 ]
  [[ "$output" == "test audit"* ]]
  [ "$(cat .git/ci-local.push.ok)" = "$(git rev-parse 'HEAD^{tree}')" ]
  [ ! -f .git/ci-local.ok ]
  [ ! -f .git/ci-local.greens ]
}

@test "push never runs a stand job, the release gate's alone" {
  JAGT_CI_JOBS_FOR="echo test heavy" JAGT_CI_LOCAL_SUITE=echo run "$script" push
  [[ "$output" != *stand* ]]
}

# bats test_tags=exit:1
@test "a red push run records nothing" {
  JAGT_CI_JOBS_FOR="echo test" JAGT_CI_LOCAL_SUITE=false run "$script" push
  [ "$status" -eq 1 ]
  [ ! -f .git/ci-local.push.ok ]
}

@test "a push run whose job list fails runs nothing and records nothing" {
  JAGT_CI_JOBS_FOR=false JAGT_CI_LOCAL_SUITE=echo run "$script" push
  [ "$status" -eq 1 ]
  [ ! -f .git/ci-local.push.ok ]
}
