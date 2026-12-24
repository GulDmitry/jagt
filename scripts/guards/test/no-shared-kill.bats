# scenario: guards/a-stop-behind-a-wrapper
hook="$BATS_TEST_DIRNAME/../no-shared-kill.sh"

run_cmd() {
  printf '%s' "$1" | "$hook" "${@:2}"
}

denies() {
  run run_cmd "$1" "${@:2}"
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:* ]]
}

passes() {
  run run_cmd "$1" "${@:2}"
  [ "$status" -eq 0 ]
  [ -z "$output" ]
}

for cmd in \
  "gradle --stop" \
  "./gradlew --stop" \
  "cd orchestrator-backend && ./gradlew --stop" \
  "/opt/gradle/bin/gradle build --stop" \
  "killall java" \
  "killall -9 GradleDaemon" \
  "pkill -f gradle" \
  "cd x; pkill -9 java" \
  "echo go | pkill GradleDaemon" \
  "sh -c 'killall gradle'" \
  'bash -c "pkill java"' \
  "eval pkill java" \
  "kill \$PPID" \
  "kill -9 \${PPID}" \
  "docker ps -q | xargs -r docker kill" \
  "docker ps -aq | xargs docker rm -f" \
  "docker container ls -q | xargs docker container stop" \
  "docker kill \$(docker ps -q)" \
  "docker rm -f \"\$(docker ps -aq)\"" \
  "docker system prune -af" \
  "docker container prune -f" \
  "gradlew --stop" \
  "../gradlew --stop" \
  "./gradlew -q --stop" \
  "./gradlew --stop -q" \
  "./gradlew -p ../harness --stop" \
  "./gradlew build; ./gradlew --stop" \
  "./gradlew build || ./gradlew --stop" \
  "timeout 60 ./gradlew --stop" \
  "timeout --foreground 60 ./gradlew --stop" \
  "timeout -k 5 60 ./gradlew --stop" \
  "~/bin/gradle-slot ./gradlew --stop" \
  "timeout --foreground 600 ~/bin/gradle-slot ./gradlew --stop" \
  "env FOO=1 ./gradlew --stop" \
  "env -u SOME_VAR ./gradlew --stop" \
  "GRADLE_OPTS=-Xmx1g ./gradlew --stop" \
  "nohup ./gradlew --stop" \
  "nice ./gradlew --stop" \
  "sudo ./gradlew --stop" \
  "(cd x && ./gradlew --stop)" \
  "echo \$(./gradlew --stop)" \
  "sh -c './gradlew --stop'" \
  "bash -lc \"cd x && gradlew --stop\"" \
  "eval './gradlew --stop'" \
  "timeout 5 pkill java" \
  "env X=1 killall GradleDaemon" \
  "~/bin/gradle-slot pkill -f gradle" \
  "sh -c 'timeout 5 killall java'"; do
  bats_test_function --description "no-shared-kill denies: ${cmd//[\$\`()\"]/#}" -- denies "$cmd"
done

for cmd in \
  "kill 4242" \
  "kill -9 4242" \
  "pkill -f my-own-script" \
  "killall node" \
  "./gradlew build --no-daemon" \
  "./gradlew test --tests FooTest" \
  "cat gradle.properties" \
  "kill \$!" \
  "kill %1" \
  "kill \$FAKE_PPID" \
  "echo \"kill \$PPID\"" \
  "grep -rn 'gradlew --stop' docs" \
  "echo 'run ./gradlew --stop'" \
  "git log --grep='pkill java'" \
  "git commit -m 'pkill java kills every build'" \
  "~/bin/gradle-slot ./gradlew -q testsFor" \
  "timeout --foreground 900 ~/bin/gradle-slot ./gradlew build" \
  "./gradlew --status" \
  "env FOO=1 ./gradlew build --stacktrace" \
  "timeout 5 killall node" \
  "grep -rn gradlew --stop docs" \
  "echo gradlew --stop" \
  "ls gradlew && echo --stop" \
  "git commit -m \"never run ./gradlew --stop\"" \
  "docker kill jagt-run-42" \
  "docker ps -q | wc -l" \
  "docker ps -q --filter label=run=42 | xargs -r docker kill" \
  "docker rm -f \$(docker ps -aq --filter name=suite-42)"; do
  bats_test_function --description "no-shared-kill passes: ${cmd//[\$\`()\"]/#}" -- passes "$cmd"
done

# bats test_tags=exit:2
@test "a kill of a variable named as an argument is denied" {
  denies 'kill $SESSION_PID' SESSION_PID
  denies 'kill -TERM "$SESSION_PID"' SESSION_PID
  denies 'kill ${OTHER_PID}' SESSION_PID OTHER_PID
}

# bats test_tags=exit:0
@test "a kill of a variable not named as an argument passes" {
  passes 'kill $SESSION_PID'
  passes 'kill $SESSION_PID_X' SESSION_PID
}

# bats test_tags=exit:0
@test "empty input passes" {
  run bash -c "echo -n '' | $hook"
  [ "$status" -eq 0 ]
  [ -z "$output" ]
}

@test "a heredoc body naming killall gradle passes" {
  run run_cmd $'git commit -F - <<\'EOF\'\nkillall gradle is refused\nEOF'
  [ "$status" -eq 0 ]
  [ -z "$output" ]
}
