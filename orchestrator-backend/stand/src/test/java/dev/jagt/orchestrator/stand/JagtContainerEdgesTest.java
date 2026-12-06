package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JagtContainerEdgesTest {

  @TempDir private Path dir;

  @Test
  void theScreensAreTheTmuxPanesTextWhenTheServerRuns() {
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "=== s:0 work\nhi\n");
    StandBoard board = new StandBoard(9000);

    try (var container =
        new JagtContainer(dir, 9000, board, shell, Map.of(), Duration.ofMinutes(5))) {

      assertThat(container.inspection().screens()).isEqualTo("=== s:0 work\nhi\n");
      assertThat(container.port()).isEqualTo(9000);
      assertThat(container.board()).isSameAs(board);
    }
  }

  @Test
  void noScreensWhenTheTmuxServerIsNotRunning() {
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(1, "no server");

    try (var container =
        new JagtContainer(
            dir, 9000, new StandBoard(9000), shell, Map.of(), Duration.ofMinutes(5))) {

      assertThat(container.inspection().screens()).isEmpty();
    }
  }

  @Test
  void theJagtPidIsZeroWhenNoJvmRuns() {
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(1, "");

    try (var container =
        new JagtContainer(
            dir, 9000, new StandBoard(9000), shell, Map.of(), Duration.ofMinutes(5))) {

      assertThat(container.inspection().pid()).isZero();
    }
  }

  @Test
  void restartingFailsWhenNoJvmRunsInTheContainerAndKeepsTheEarlierOutput() throws Exception {
    StandShell.Runner shell =
        (_, command, _) -> {
          return new StandShell.Result(command.contains("pkill") ? 1 : 0, "log");
        };
    try (var container =
        new JagtContainer(
            dir, 9000, new StandBoard(9000), shell, Map.of(), Duration.ofMinutes(5))) {

      assertThatThrownBy(() -> container.restart(Restart.JVM))
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining("was not running in its container");
      assertThat(dir.resolve("jagt.out.before-restart")).hasContent("log");
      assertThat(Files.exists(dir.resolve("jagt.out"))).isFalse();
    }
  }

  @Test
  void theLogOfContainerWhoseRootIsGoneCannotBeKept() {
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "log");
    assertThatThrownBy(
            new JagtContainer(
                        dir.resolve("gone"),
                        9000,
                        new StandBoard(9000),
                        shell,
                        Map.of(),
                        Duration.ofMinutes(5))
                    .inspection()
                ::logs)
        .isInstanceOf(StandFailure.class);
  }

  @Test
  void theJagtPidSkipsOutputLinesThatAreNotNumbers() {
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "no such process\n4242\n");

    try (var container =
        new JagtContainer(
            dir, 9000, new StandBoard(9000), shell, Map.of(), Duration.ofMinutes(5))) {

      assertThat(container.inspection().pid()).isEqualTo(4242);
    }
  }
}
