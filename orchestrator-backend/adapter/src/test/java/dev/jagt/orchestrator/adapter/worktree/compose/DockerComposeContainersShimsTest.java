package dev.jagt.orchestrator.adapter.worktree.compose;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DockerComposeContainersShimsTest {

  private final DockerComposeContainers containers =
      new DockerComposeContainers(mock(Processes.class));

  @Test
  void putsTheCommandsOfBothComposeFormsInTheWorktreeAndReturnsTheirFolder(@TempDir Path worktree) {
    Optional<Path> folder = containers.installCommands(worktree);

    assertThat(folder).contains(worktree.resolve(".jagt/bin"));
    assertThat(worktree.resolve(".jagt/bin/docker")).isExecutable();
    assertThat(worktree.resolve(".jagt/bin/docker-compose")).isExecutable();
  }

  @Test
  void writesTheProjectNameOfTheWorktreeForTheCommandsToRead(@TempDir Path worktree)
      throws Exception {
    containers.writeStackName(worktree);

    assertThat(Files.readString(worktree.resolve(".jagt/compose-project")))
        .isEqualTo(containers.environment(worktree).get("COMPOSE_PROJECT_NAME"));
  }

  @Test
  void startsTheStackAndWaitsUntilItIsUp() {
    assertThat(containers.startCommand()).contains("docker compose up -d --wait");
  }
}
