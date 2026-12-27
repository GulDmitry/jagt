package dev.jagt.orchestrator.adapter.worktree.compose;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class DockerComposeContainersTest {

  @Test
  void takesDownTheProjectInsideTheWorktreeAndNeverOneOutside(@TempDir Path worktree)
      throws Exception {
    Path real = worktree.toRealPath();
    String json =
        "[{\"Name\":\"alpha\",\"ConfigFiles\":\""
            + real
            + "/compose.yml\"},{\"Name\":\"beta\",\"ConfigFiles\":\"/elsewhere/compose.yml\"}]";
    Processes runner = mock(Processes.class);
    when(runner.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, json, ""));
    String docker = Executables.resolve("docker");

    new DockerComposeContainers(runner).stop(real);

    verify(runner)
        .run(
            isNull(),
            any(Duration.class),
            eq(List.of(docker, "compose", "-p", "alpha", "down", "-v", "--remove-orphans")));
    verify(runner, never())
        .run(
            isNull(),
            any(Duration.class),
            eq(List.of(docker, "compose", "-p", "beta", "down", "-v", "--remove-orphans")));
  }

  @Test
  void namesProjectAfterRepositoryAndTaskInLowerCase() {
    Map<String, String> environment =
        new DockerComposeContainers(mock(Processes.class))
            .environment(Path.of("/data/tasks/ABC-42/worktrees/Shop.Web"));

    assertThat(environment).containsExactly(Map.entry("COMPOSE_PROJECT_NAME", "shop-web-abc-42"));
  }

  @Test
  void namesTwoTasksOfOneRepositoryApart() {
    DockerComposeContainers containers = new DockerComposeContainers(mock(Processes.class));

    assertThat(containers.environment(Path.of("/data/tasks/ABC-1/worktrees/shop")))
        .isNotEqualTo(containers.environment(Path.of("/data/tasks/ABC-2/worktrees/shop")));
  }

  static Stream<Arguments> stopsOfTheTasksOwnProject() {
    BiConsumer<WorktreeContainers, Path> removal = WorktreeContainers::stop;
    BiConsumer<WorktreeContainers, Path> suspension = WorktreeContainers::suspend;
    return Stream.of(
        Arguments.of(
            removal, List.of("compose", "-p", "shop-abc-42", "down", "-v", "--remove-orphans")),
        Arguments.of(suspension, List.of("compose", "-p", "shop-abc-42", "stop")));
  }

  @ParameterizedTest
  @MethodSource("stopsOfTheTasksOwnProject")
  void stopsTheTasksOwnProjectEvenWhenComposeListsNone(
      BiConsumer<WorktreeContainers, Path> stop, List<String> words, @TempDir Path root)
      throws Exception {
    Path worktree = Files.createDirectories(root.toRealPath().resolve("ABC-42/worktrees/shop"));
    Processes runner = mock(Processes.class);
    when(runner.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[]", ""));

    stop.accept(new DockerComposeContainers(runner), worktree);

    verify(runner)
        .run(
            isNull(),
            any(Duration.class),
            argThat(command -> command.subList(1, command.size()).equals(words)));
  }

  @Test
  void suspendThrowsNothingWhenComposeFails(@TempDir Path root) throws Exception {
    Path worktree = Files.createDirectories(root.toRealPath().resolve("ABC-42/worktrees/shop"));
    Processes runner = mock(Processes.class);
    when(runner.run(isNull(), any(Duration.class), anyList()))
        .thenThrow(new Processes.CommandFailed("timed out", new IllegalStateException()));

    new DockerComposeContainers(runner).suspend(worktree);

    verify(runner).run(isNull(), any(Duration.class), anyList());
  }

  @ParameterizedTest
  @CsvSource({"0,INFO,worktree containers stopped", "3,WARN,worktree containers stop failed"})
  void logsEachProjectsDownAtTheLevelOfItsExit(
      int exit, String level, String event, @TempDir Path root) throws Exception {
    Path worktree = Files.createDirectories(root.toRealPath().resolve("ABC-42/worktrees/shop"));
    Processes runner = mock(Processes.class);
    when(runner.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(new Processes.Result(exit, "", "no such network"));

    try (FakeLogCapture log = new FakeLogCapture(ComposeStacks.class)) {
      new DockerComposeContainers(runner).stop(worktree);

      assertThat(log.events())
          .singleElement()
          .satisfies(logged -> {
            assertThat(logged.getLevel().toString()).isEqualTo(level);
            assertThat(logged.getMessage()).isEqualTo(event);
            assertThat(logged.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("exit=" + exit);
          });
    }
  }

  @Test
  void staysSilentWhenDockerIsNotInstalled(@TempDir Path worktree) {
    Processes runner = mock(Processes.class);
    when(runner.run(isNull(), any(Duration.class), anyList()))
        .thenThrow(new Processes.CommandFailed("Failed to start command", new IOException()));

    try (FakeLogCapture log = new FakeLogCapture(ComposeStacks.class)) {
      new DockerComposeContainers(runner).stop(worktree);

      assertThat(log.events()).isEmpty();
    }
  }

  @Test
  void stopsNothingAndThrowsNothingWhenDockerIsNotInstalled(@TempDir Path worktree) {
    Processes runner = mock(Processes.class);
    when(runner.run(isNull(), any(Duration.class), anyList()))
        .thenThrow(new Processes.CommandFailed("Failed to start command", new IOException()));

    new DockerComposeContainers(runner).stop(worktree);

    verify(runner).run(isNull(), any(Duration.class), anyList());
  }
}
