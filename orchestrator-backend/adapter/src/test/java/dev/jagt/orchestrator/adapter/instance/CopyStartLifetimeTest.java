package dev.jagt.orchestrator.adapter.instance;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CopyStartLifetimeTest {

  @Tag("scenario:instances/a-process-a-test-starts-ends-with-its-starter")
  @ParameterizedTest
  @ValueSource(strings = {"wait", "true"})
  void theBoardEndsOnceTheProcessThatStartedItIsGone(String launcherEnd, @TempDir Path dir)
      throws Exception {
    String java = ProcessHandle.current().info().command().orElseThrow();
    Path jar = FakeBoard.jar(dir.resolve("fake.jar"));
    Process launcher =
        new ProcessBuilder(
                "sh",
                "-c",
                "\"$0\" -jar \"$1\" --server.port=0 >/dev/null 2>&1 & echo $!; " + launcherEnd,
                java,
                jar.toString())
            .start();
    ProcessHandle board;
    try (BufferedReader out =
        new BufferedReader(
            new InputStreamReader(launcher.getInputStream(), StandardCharsets.UTF_8))) {
      board = ProcessHandle.of(Long.parseLong(out.readLine().strip())).orElseThrow();
    }

    try {
      launcher.destroyForcibly().waitFor();
      board.onExit().join();
      assertThat(board.isAlive()).isFalse();
    } finally {
      board.destroyForcibly();
    }
  }
}
