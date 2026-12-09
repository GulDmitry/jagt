package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HostReadEffectTest {

  @TempDir private Path root;

  @Test
  void stopQuotesEachCauseTheUnreadReadsGaveOnce() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(c -> c.withChecksUnread(new ChecksUnread(1_000, "403 Forbidden")))
            .withChecks(c -> c.withChecksUnread(new ChecksUnread(2_000, "")))
            .withChecks(c -> c.withChecksUnread(new ChecksUnread(3_000, "403 Forbidden"))));

    String evidence =
        new HostReadEffect(state)
            .evidence(
                "ABC-42", new TaskStop(TaskStop.Trigger.CHECKS, 4_000, "checks cannot be read"));

    assertThat(evidence).isEqualTo("checks cannot be read: 403 Forbidden; the read gave no cause");
  }
}
