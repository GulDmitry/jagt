package dev.jagt.orchestrator.adapter.worktree;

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
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class DockerComposeContainersTest {

  @Test
  void selectsOnlyProjectsWhoseComposeFileLiesUnderTheWorktree() {
    String json =
        """
        [{"Name":"alpha","ConfigFiles":"/work/wt/app/compose.yml,/work/other/o.yml"},
         {"Name":"beta","ConfigFiles":"/work/other/compose.yml"},
         {"Name":"gamma","ConfigFiles":"/work/wt-sibling/compose.yml"}]
        """;

    List<String> projects =
        DockerComposeContainers.ComposeProjects.under(json, List.of(Path.of("/work/wt")));

    assertThat(projects).containsExactly("alpha");
  }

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
  @ValueSource(
      strings = {
        "docker compose up -d --wait",
        "docker compose -f ci.yml up -d",
        "docker-compose up -d"
      })
  void readsEveryFormOfComposeUpAsStartingTheStack(String line) {
    DockerComposeContainers containers = new DockerComposeContainers(mock(Processes.class));

    assertThat(containers.starts(List.of(line.split(" ")))).isTrue();
    assertThat(containers.enters(List.of(line.split(" ")))).isFalse();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "docker compose exec app ./check",
        "docker compose -f ci.yml exec -T app ./check",
        "docker-compose exec app ./check"
      })
  void readsEveryFormOfComposeExecAsEnteringTheStack(String line) {
    DockerComposeContainers containers = new DockerComposeContainers(mock(Processes.class));

    assertThat(containers.enters(List.of(line.split(" ")))).isTrue();
    assertThat(containers.starts(List.of(line.split(" ")))).isFalse();
  }

  @Test
  void readsNoStackInProgramsThatAreNotCompose() {
    DockerComposeContainers containers = new DockerComposeContainers(mock(Processes.class));

    assertThat(containers.starts(List.of("./gradlew", "up"))).isFalse();
    assertThat(containers.enters(List.of("./gradlew", "exec"))).isFalse();
  }

  @Test
  void saysTheRuntimeIsDownOnlyWhenTheDockerDaemonCannotBeReached() {
    DockerComposeContainers containers = new DockerComposeContainers(mock(Processes.class));

    assertThat(containers.runtimeDown("Cannot connect to the Docker daemon at unix:///x")).isTrue();
    assertThat(containers.runtimeDown("expected: 3 but was: 4")).isFalse();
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
