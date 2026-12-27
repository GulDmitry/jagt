package dev.jagt.orchestrator.command.stats;

import static dev.jagt.orchestrator.command.master.TestMovedByTaskBuilder.doneAfterMoveTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop.Trigger;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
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
  void roundsTheShareApprovedAtFirstReviewOfTwoApprovedTasks() {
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
                                    new StatusChange(TaskStatus.APPROVED, HOUR, null))))
                        .build(),
                    2 * HOUR),
                FinishedTask.of(
                    "ABC-2",
                    TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                        .standing(sb ->
                            sb.history(
                                List.of(
                                    new StatusChange(TaskStatus.CI_POLLING, 0, null),
                                    new StatusChange(TaskStatus.CI_FAILED, HOUR, null),
                                    new StatusChange(TaskStatus.CI_POLLING, 2 * HOUR, null),
                                    new StatusChange(TaskStatus.APPROVED, 3 * HOUR, null))))
                        .build(),
                    4 * HOUR)));

    assertThat(renderer.render())
        .contains("approved at first review: 1 of 2 tasks that reached approval (50%)");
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

  @Test
  @Tag("scenario:refine/stats-groups-master-verdicts-by-version")
  void countsEachVersionsVerdictsApartAndUnstampedRowsUnderTheirOwnName() {
    FinishedTask.Stamp first = new FinishedTask.Stamp(Map.of("master", "aaaaaaaaaaaa"), "opus");
    FinishedTask.Stamp second = new FinishedTask.Stamp(Map.of("master", "bbbbbbbbbbbb"), null);
    TaskState deployed = doneAfterMoveTo(TaskStatus.DEPLOYED, ActionOrigin.BOARD).build();
    TaskState reverted = doneAfterMoveTo(TaskStatus.REVERTED, ActionOrigin.BOARD).build();
    when(finished.all())
        .thenReturn(
            List.of(
                FinishedTask.of("ABC-1", deployed, 1L, "ready").withStamp(first),
                FinishedTask.of("ABC-2", reverted, 1L, "ready").withStamp(first),
                FinishedTask.of("ABC-3", deployed, 1L, "not ready").withStamp(second),
                FinishedTask.of("ABC-4", deployed, 1L, "ready")));

    assertThat(renderer.render())
        .contains(
            "master brief aaaaaaaaaaaa, model opus: 2 judged, 2 passed, 1 passed then reverted,"
                + " 0 failed then deployed")
        .contains(
            "master brief bbbbbbbbbbbb, model inherited: 1 judged, 0 passed, 0 passed then"
                + " reverted, 1 failed then deployed")
        .contains("unstamped: 1 judged, 1 passed, 0 passed then reverted, 0 failed then deployed");
  }

  @Test
  @Tag("scenario:refine/stats-groups-master-verdicts-by-version")
  void listsNoVersionWhereNoFinishedTaskWasJudged() {
    when(finished.all())
        .thenReturn(
            List.of(
                FinishedTask.of(
                    "ABC-1",
                    doneAfterMoveTo(TaskStatus.DEPLOYED, ActionOrigin.BOARD).build(),
                    1L)));

    assertThat(renderer.render()).doesNotContain("by version");
  }
}
