package dev.jagt.orchestrator.adapter.worktree.compose;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.host.Processes;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DockerComposeContainersWordsTest {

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
}
