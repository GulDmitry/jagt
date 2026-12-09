package dev.jagt.orchestrator.service.deploy;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InfraRetryReadsTest {

  @TempDir private Path dir;

  private StateService state;
  private InfraRetryReads retries;

  private static final Instant NOW = Instant.parse("2026-10-29T10:00:00Z");

  @BeforeEach
  void startsWithAnEmptyState() {
    state = stateService().withRoot(dir).build();
    retries =
        new InfraRetryReads(
            state,
            mock(TaskStops.class),
            InfraWaitProperties.defaults(),
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Nested
  class RetryReading {
    @Test
    void waitsWhereDeployedTaskWhoseDeployPipelineDiedOnInfrastructure() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
              .checks(cb -> cb.pipelineStatus("success"))
              .build());

      assertThat(retries.stillWaiting("ABC-42")).isTrue();
    }
  }

  @Nested
  class RetryApplicability {
    @Test
    void waitsOnlyWhileTheTaskIsOpenAndItsChecksStillReadRed() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .checks(cb -> cb.pipelineStatus("failed"))
              .build());
      state.putTask(
          "ABC-43",
          TaskStateBuilder.of("proj", "/wt2", TaskStatus.CI_POLLING)
              .checks(cb -> cb.pipelineStatus("running"))
              .build());

      assertThat(retries.stillWaiting("ABC-42")).isTrue();
      assertThat(retries.stillWaiting("ABC-43")).isFalse();
      assertThat(retries.stillWaiting("ABC-44")).isFalse();
    }

    @Test
    void doesNotApplyWhereTheTaskIsPastItsReview() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());
      state.putTask("ABC-43", TaskStateBuilder.of("proj", "/wt2", TaskStatus.DEPLOYED).build());
      state.putTask(
          "ABC-44", TaskStateBuilder.of("proj", "/wt3", TaskStatus.DEPLOY_CONFLICT).build());
      state.putTask("ABC-45", TaskStateBuilder.of("proj", "/wt4", TaskStatus.REVERTED).build());

      assertThat(retries.applies("ABC-42")).isTrue();
      assertThat(retries.applies("ABC-43")).isFalse();
      assertThat(retries.applies("ABC-44")).isFalse();
      assertThat(retries.applies("ABC-45")).isFalse();
    }
  }
}
