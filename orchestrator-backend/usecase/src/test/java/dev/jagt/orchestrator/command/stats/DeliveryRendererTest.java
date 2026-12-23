package dev.jagt.orchestrator.command.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop.Trigger;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DeliveryRendererTest {

  private static final long HOUR = 3_600_000L;

  private final FinishedTasks finished = mock(FinishedTasks.class);
  private final DeliveryRenderer renderer = new DeliveryRenderer(finished);

  @Test
  void writesMedianAndP85PerStageInOneRowWithTaskCount() {
    when(finished.all())
        .thenReturn(
            List.of(
                FinishedTask.of(
                    "ABC-1",
                    TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                        .standing(sb ->
                            sb.history(
                                List.of(
                                    new StatusChange(TaskStatus.CI_POLLING, 0, null),
                                    new StatusChange(TaskStatus.APPROVED, 2 * HOUR, null))))
                        .build(),
                    3 * HOUR)));

    String report = renderer.render();

    assertThat(report)
        .containsPattern("approved\\s+2h\\s+2h\\s+1\\n")
        .containsPattern("deployed\\s+-\\s+-\\s+0\\n")
        .contains("approved at first review: 1 of 1 tasks that reached approval (100%)")
        .contains("attempts reaching merge: 0 of 1 rounds out for review (0%)");
  }

  @Test
  void writesStopsByReasonWithTheirCounts() {
    when(finished.all())
        .thenReturn(
            List.of(
                FinishedTask.of(
                    "ABC-1",
                    TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                        .standing(sb -> sb.stopTally(Map.of(Trigger.MISS, 3, Trigger.ROUNDS, 2)))
                        .build(),
                    HOUR)));

    assertThat(renderer.render())
        .contains("stops by reason: no case for this step 3, same round sent too often 2\n");
  }

  @Test
  void saysUnknownWhereNoTaskFinishedAndNoStopWasMet() {
    when(finished.all()).thenReturn(List.of());

    String report = renderer.render();

    assertThat(report)
        .contains("approved at first review: unknown")
        .contains("attempts reaching merge: unknown")
        .contains("stops by reason: none");
  }
}
