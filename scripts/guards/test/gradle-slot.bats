script="$BATS_TEST_DIRNAME/../../../orchestrator-backend/scripts/gradle-slot.sh"

setup() {
  dir=$(mktemp -d)
  export GRADLE_SLOT_DIR="$dir" GRADLE_SLOTS=1 GRADLE_SLOT_POLL=0.1
  unset GRADLE_SLOT_HELD
}

teardown() {
  rm -rf "$dir"
}

# bats test_tags=exit:0
@test "a free slot runs the command and returns its exit code" {
  run "$script" sh -c 'exit 7'
  [ "$status" -eq 7 ]
  [[ "$output" == *"slot 1"* ]]
}

@test "the slot is released when the command ends" {
  "$script" true
  [ ! -d "$dir/1" ]
}

@test "the command sees the slot it holds" {
  run "$script" sh -c 'echo held=$GRADLE_SLOT_HELD'
  [[ "$output" == *"held=1"* ]]
}

@test "a call nested under a held slot runs at once without taking another" {
  GRADLE_SLOT_HELD=1 run "$script" echo nested
  [ "$status" -eq 0 ]
  [ "$output" = "nested" ]
  [ ! -d "$dir/1" ]
}

# bats test_tags=exit:75
@test "a full cap makes the next call wait, then exit 75 when none frees" {
  mkdir "$dir/1"
  echo $$ > "$dir/1/pid"
  GRADLE_SLOT_WAIT=1 run "$script" true
  [ "$status" -eq 75 ]
  [[ "$output" == *"no slot free"* ]]
}

@test "a slot whose holder died is reclaimed" {
  mkdir "$dir/1"
  sh -c 'echo $$' > "$dir/1/pid"
  run "$script" echo reclaimed
  [ "$status" -eq 0 ]
  [[ "$output" == *"reclaimed"* ]]
}

@test "a waiting call starts once the holder ends" {
  export GRADLE_SLOTS=1
  sleep 1 &
  mkdir "$dir/1"
  echo $! > "$dir/1/pid"
  echo /elsewhere > "$dir/1/tree"
  GRADLE_SLOT_WAIT=10 GRADLE_SLOT_POLL=0.2 run "$script" echo after
  [ "$status" -eq 0 ]
  [[ "$output" == *"after"* ]]
}

@test "the cap is the number of slots configured" {
  export GRADLE_SLOTS=2
  mkdir "$dir/1"
  echo $$ > "$dir/1/pid"
  run "$script" true
  [[ "$output" == *"slot 2"* ]]
}

# bats test_tags=exit:76
@test "a second call from the same tree is refused naming the holder while the first holds a slot" {
  export GRADLE_SLOTS=2
  mkdir "$dir/1"
  echo $$ > "$dir/1/pid"
  git rev-parse --show-toplevel 2>/dev/null > "$dir/1/tree" || pwd -P > "$dir/1/tree"
  run "$script" true
  [ "$status" -eq 76 ]
  [[ "$output" == *"pid $$"* ]]
}

@test "a call from another tree takes a free slot beside a held one" {
  export GRADLE_SLOTS=2
  mkdir "$dir/1"
  echo $$ > "$dir/1/pid"
  echo /elsewhere > "$dir/1/tree"
  run "$script" true
  [ "$status" -eq 0 ]
  [[ "$output" == *"slot 2"* ]]
}

@test "a finished run logs its slot, its wait, its run seconds and its exit on one line" {
  run "$script" sh -c 'exit 7'
  [[ "$output" == *"slot 1 waited 0s ran 0s exit 7"* ]]
}

@test "with no count named a slot count is 3, and turbo is 4" {
  unset GRADLE_SLOTS GRADLE_PACE
  for i in 1 2 3; do mkdir "$dir/$i"; echo $$ > "$dir/$i/pid"; echo "/held$i" > "$dir/$i/tree"; done
  GRADLE_SLOT_WAIT=1 run "$script" true
  [ "$status" -eq 75 ]
  GRADLE_PACE=turbo run "$script" true
  [[ "$output" == *"slot 4"* ]]
  mkdir "$dir/4"; echo $$ > "$dir/4/pid"; echo "/held4" > "$dir/4/tree"
  GRADLE_PACE=turbo GRADLE_SLOT_WAIT=1 run "$script" true
  [ "$status" -eq 75 ]
}

@test "a count named in GRADLE_SLOTS wins over the pace" {
  export GRADLE_PACE=turbo GRADLE_SLOTS=1
  mkdir "$dir/1"
  echo $$ > "$dir/1/pid"
  echo /held > "$dir/1/tree"
  GRADLE_SLOT_WAIT=1 run "$script" true
  [ "$status" -eq 75 ]
}

@test "turbo asks the build for a quick run" {
  unset ORG_GRADLE_PROJECT_quick
  GRADLE_PACE=turbo run "$script" sh -c 'echo quick=${ORG_GRADLE_PROJECT_quick:-unset}'
  [[ "$output" == *"quick=true"* ]]
}

@test "any other pace asks for no quick run" {
  unset ORG_GRADLE_PROJECT_quick
  GRADLE_PACE=normal run "$script" sh -c 'echo quick=${ORG_GRADLE_PROJECT_quick:-unset}'
  [[ "$output" == *"quick=unset"* ]]
}

@test "a run gets 0.3 of the cores in JUnit threads" {
  run "$script" sh -c 'echo factor=$ORG_GRADLE_PROJECT_testFactor'
  [[ "$output" == *"factor=0.3"* ]]
}

@test "a factor the caller sets is kept" {
  ORG_GRADLE_PROJECT_testFactor=2 run "$script" sh -c 'echo factor=$ORG_GRADLE_PROJECT_testFactor'
  [[ "$output" == *"factor=2"* ]]
}

@test "a run starts at most 2 Gradle workers at once" {
  GRADLE_OPTS= run "$script" sh -c 'echo opts=$GRADLE_OPTS'
  [[ "$output" == *"-Dorg.gradle.workers.max=2"* ]]
}

@test "a worker count the caller sets in GRADLE_WORKERS is used" {
  GRADLE_OPTS= GRADLE_WORKERS=5 run "$script" sh -c 'echo opts=$GRADLE_OPTS'
  [[ "$output" == *"-Dorg.gradle.workers.max=5"* ]]
}

@test "a worker count the caller sets in GRADLE_OPTS is kept beside its other options" {
  GRADLE_OPTS="-Xmx64m -Dorg.gradle.workers.max=7" run "$script" sh -c 'echo opts=$GRADLE_OPTS'
  [[ "$output" == *"opts=-Xmx64m -Dorg.gradle.workers.max=7"* ]]
  [[ "$output" != *"workers.max=2"* ]]
}
