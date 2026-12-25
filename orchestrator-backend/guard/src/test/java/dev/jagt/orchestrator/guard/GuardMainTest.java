package dev.jagt.orchestrator.guard;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GuardMainTest {

  @ParameterizedTest(name = "{0} is given {1}: exit {2}")
  @CsvSource(
      delimiterString = " ⇒ ",
      quoteCharacter = '¶',
      textBlock =
          """
          no-poll-loop ⇒ until [ -f x ]; do sleep 1; done ⇒ 2
          no-shared-kill ⇒ timeout 5 ./gradlew --stop ⇒ 2
          no-change-dir-delete ⇒ rm -rf openspec/changes/abc-42 ⇒ 2
          reviewer-read-only ⇒ git commit -m x ⇒ 2
          no-shell-write-to-tracked ⇒ echo hi > /dev/null ⇒ 0
          read-first ⇒ ¶¶ ⇒ 0
          no-poll-loop ⇒ ls ⇒ 0
          no-such-guard ⇒ ls ⇒ 1
          """)
  void theGuardScriptExitsAsItsVerdictSays(String guard, String stdin, int exit)
      throws IOException, InterruptedException {
    Path root = Path.of("").toAbsolutePath().resolve("../..").normalize();
    ProcessBuilder process =
        new ProcessBuilder(root.resolve("scripts/guards/lib/run.sh").toString(), guard);
    process.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
    Process started = process.start();
    started.getOutputStream().write(stdin.getBytes(StandardCharsets.UTF_8));
    started.getOutputStream().close();

    assertThat(started.waitFor()).isEqualTo(exit);
  }
}
