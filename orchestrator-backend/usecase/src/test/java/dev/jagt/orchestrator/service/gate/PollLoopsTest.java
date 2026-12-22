package dev.jagt.orchestrator.service.gate;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PollLoopsTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "until gh pr view 7; do sleep 30; done",
        "while ! curl -s localhost:3000; do sleep 5; done",
        "for i in 1 2 3; do sleep 1; done",
        "cd /wt && until [ -f out.log ]; do\n  sleep 2\ndone",
        "while ! test -f x; do sleep 1; done; echo ready",
        "sh -c 'until test -f x; do sleep 1; done'",
        "eval \"while test -f x; do sleep 1; done\"",
        "watch -n 5 ls",
        "cd /wt && sudo watch ls",
        "nohup /usr/bin/watch ls"
      })
  void refusesWaitThatPollsAndNamesTheBoundedForms(String command) {
    assertThat(PollLoops.refusal(command))
        .get()
        .asString()
        .contains("background")
        .contains("timeout");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "sleep 5",
        "for f in a b; do echo $f; done; sleep 5",
        "git fetch && sleep 2 && git status",
        "while read f; do echo $f; done < files.txt",
        "for f in a b; do echo $f; done",
        "echo 'until x; do sleep 1; done'",
        "git commit -m \"for each while sleep 1\"",
        "cat <<EOF\nuntil x; do sleep 1; done\nEOF",
        "git status | grep watch",
        "echo watch the build",
        "timeout 600 ./gradlew -q test"
      })
  void letsLineWaitOnceOrLoopWithoutSleep(String command) {
    assertThat(PollLoops.refusal(command)).isEmpty();
  }
}
