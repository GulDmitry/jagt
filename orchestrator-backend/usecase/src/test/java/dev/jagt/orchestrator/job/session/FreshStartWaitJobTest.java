package dev.jagt.orchestrator.job.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.FreshStarts;
import dev.jagt.orchestrator.service.PartPointing;
import dev.jagt.orchestrator.service.PartRestarts;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.util.List;
import org.junit.jupiter.api.Test;

class FreshStartWaitJobTest {

  private final FreshStarts freshStarts = mock(FreshStarts.class);
  private final PartPointing pointing = mock(PartPointing.class);
  private final PartRestarts restarts = mock(PartRestarts.class);
  private final FreshStartWaitJob job = new FreshStartWaitJob(freshStarts, pointing, restarts);

  @Test
  void theJobIsKnownByItsConfigKeyAndDescribed() {
    assertThat(job.id()).isEqualTo("fresh-start-wait");
    assertThat(job.describe()).isNotBlank();
  }

  @Test
  void aTaskWithPartsStartsItsWaitingSessionPointsItsPartsAndRestartsPastTheLimit() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withGate(g ->
                g.withParts(List.of(PartRun.declared("p1", "proj", "the endpoint", List.of()))));

    job.run("ABC-42", task);

    verify(freshStarts).startWaitingWhenFree("ABC-42");
    verify(pointing).point("ABC-42");
    verify(restarts).restartPastLimit("ABC-42", task);
  }

  @Test
  void aTaskWithoutPartsOnlyStartsItsWaitingSession() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();

    job.run("ABC-42", task);

    verify(freshStarts).startWaitingWhenFree("ABC-42");
    verify(pointing, never()).point("ABC-42");
    verify(restarts, never()).restartPastLimit("ABC-42", task);
  }
}
