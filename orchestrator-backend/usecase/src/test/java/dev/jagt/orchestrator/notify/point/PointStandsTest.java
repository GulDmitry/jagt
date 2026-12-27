package dev.jagt.orchestrator.notify.point;

import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PointStandsTest {

  @TempDir private Path root;
  private final TaskState done = TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE).build();
  private PointStands stands;

  @BeforeEach
  void standsOfAnEmptyRoot() {
    stands =
        new PointStands(
            new InstalledRoles(orchestratorPaths().withRoot(root).build()),
            _ -> Arbiter.Profile.OFF,
            fixedConfigService().build());
  }

  @Test
  void aPointStandsUnderTheKeyItStandsAt() {
    assertThat(stands.stands(done, "done", "done")).isTrue();
  }

  @ParameterizedTest
  @CsvSource({"done,newer", "deployed,done"})
  void aPointDoesNotStandUnderAnotherPointOrAnotherKey(String point, String key) {
    assertThat(stands.stands(done, point, key)).isFalse();
  }
}
