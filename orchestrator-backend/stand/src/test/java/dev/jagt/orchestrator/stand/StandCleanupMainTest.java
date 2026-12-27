package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StandCleanupMainTest {

  @TempDir private Path directory;

  @Test
  void removesTheRootsOfDeadRuns() throws Exception {
    Path base = Files.createDirectories(directory.resolve("tmp")).toRealPath();
    Files.createDirectory(base.resolve("jagt-stand-999999999-1"));
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "");

    StandCleanup.clean(base, directory.resolve("failed"), shell);

    assertThat(base.resolve("jagt-stand-999999999-1")).doesNotExist();
  }

  @Test
  void composesDownTheContainerOfDeadRunsWithTheShellItIsGiven() throws Exception {
    Path base = Files.createDirectories(directory.resolve("tmp")).toRealPath();
    Path dead = Files.createDirectory(base.resolve("jagt-stand-999999997-1"));
    new StandMarker(
            "happy-path/plain",
            999_999_997,
            StandMarker.FAILED,
            0,
            0,
            dead.getFileName().toString(),
            "")
        .writeTo(dead);
    List<List<String>> seen = new ArrayList<>();
    StandShell.Runner shell =
        (_, command, _) -> {
          seen.add(command);
          return new StandShell.Result(0, "");
        };

    StandCleanup.clean(base, directory.resolve("failed"), shell);

    assertThat(seen)
        .containsExactly(
            List.of(
                "docker",
                "compose",
                "-p",
                "jagt-stand-999999997-1",
                "down",
                "-v",
                "--remove-orphans"));
  }

  @Test
  void keepsTheRootOfTheRunWhoseProcessLives() throws Exception {
    Path base = Files.createDirectories(directory.resolve("tmp")).toRealPath();
    Path live =
        Files.createDirectory(base.resolve("jagt-stand-" + ProcessHandle.current().pid() + "-1"));
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "");

    StandCleanup.clean(base, directory.resolve("failed"), shell);

    assertThat(live).exists();
  }

  @Test
  void stopsTheTmuxServerOfAnEarlierDeletedRoot() throws Exception {
    Path base = Files.createDirectories(directory.resolve("tmp")).toRealPath();
    Path gone = Files.createDirectory(base.resolve("jagt-stand-999999998-1"));
    TestTmuxServerBuilder.Server server = TestTmuxServerBuilder.tmuxServer(directory, gone).build();
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "");
    try {
      Files.delete(gone);

      StandCleanup.clean(base, directory.resolve("failed"), shell);

      assertThat(server.running()).isFalse();
    } finally {
      server.stop();
    }
  }
}
