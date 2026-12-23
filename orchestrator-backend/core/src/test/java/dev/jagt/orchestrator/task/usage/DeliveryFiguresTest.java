package dev.jagt.orchestrator.task.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop.Trigger;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DeliveryFiguresTest {

  private static final long HOUR = 3_600_000L;

  @Test
  void givesMedianAndP85OfTheTimeStageWasFirstReached() {
    List<FinishedTask> finished =
        List.of(
            FinishedTask.of(
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(sb ->
                        sb.history(
                            List.of(
                                new StatusChange(TaskStatus.IN_PROGRESS, 0, null),
                                new StatusChange(TaskStatus.DEPLOYED, HOUR, null))))
                    .build(),
                20 * HOUR),
            FinishedTask.of(
                "ABC-2",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(sb ->
                        sb.history(
                            List.of(
                                new StatusChange(TaskStatus.IN_PROGRESS, 0, null),
                                new StatusChange(TaskStatus.DEPLOYED, 2 * HOUR, null))))
                    .build(),
                20 * HOUR),
            FinishedTask.of(
                "ABC-3",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(sb ->
                        sb.history(
                            List.of(
                                new StatusChange(TaskStatus.IN_PROGRESS, 0, null),
                                new StatusChange(TaskStatus.DEPLOYED, 10 * HOUR, null))))
                    .build(),
                20 * HOUR));

    DeliveryFigures figures = DeliveryFigures.over(finished);

    assertThat(figures.median(DeliveryStage.DEPLOYED)).isEqualTo(2 * HOUR);
    assertThat(figures.p85(DeliveryStage.DEPLOYED)).isEqualTo(10 * HOUR);
    assertThat(figures.count(DeliveryStage.DEPLOYED)).isEqualTo(3);
  }

  @Test
  void leavesTaskOutOfStageItNeverStoodIn() {
    List<FinishedTask> finished =
        List.of(
            FinishedTask.of(
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(sb ->
                        sb.history(List.of(new StatusChange(TaskStatus.IN_PROGRESS, 0, null))))
                    .build(),
                HOUR));

    DeliveryFigures figures = DeliveryFigures.over(finished);

    assertThat(figures.count(DeliveryStage.APPROVED)).isZero();
    assertThat(figures.count(DeliveryStage.TAKEN)).isEqualTo(1);
  }

  @Test
  void countsTasksApprovedAfterOneRoundAmongTheOnesThatReachedApproval() {
    List<FinishedTask> finished =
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
                4 * HOUR),
            FinishedTask.of(
                "ABC-3",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(
                        sb -> sb.history(List.of(new StatusChange(TaskStatus.CI_POLLING, 0, null))))
                    .build(),
                HOUR));

    DeliveryFigures figures = DeliveryFigures.over(finished);

    assertThat(figures.approved()).isEqualTo(2);
    assertThat(figures.approvedOnce()).isEqualTo(1);
  }

  @Test
  void countsRoundsOfTasksThatDeployedAgainstAllRoundsSent() {
    List<FinishedTask> finished =
        List.of(
            FinishedTask.of(
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(sb ->
                        sb.history(
                            List.of(
                                new StatusChange(TaskStatus.CI_POLLING, 0, null),
                                new StatusChange(TaskStatus.CI_POLLING, HOUR, null),
                                new StatusChange(TaskStatus.DEPLOYED, 2 * HOUR, null))))
                    .build(),
                3 * HOUR),
            FinishedTask.of(
                "ABC-2",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(sb ->
                        sb.history(
                            List.of(
                                new StatusChange(TaskStatus.CI_POLLING, 0, null),
                                new StatusChange(TaskStatus.DEPLOYED, HOUR, null))))
                    .build(),
                2 * HOUR),
            FinishedTask.of(
                "ABC-3",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(sb ->
                        sb.history(
                            List.of(
                                new StatusChange(TaskStatus.CI_POLLING, 0, null),
                                new StatusChange(TaskStatus.CI_POLLING, HOUR, null))))
                    .build(),
                2 * HOUR));

    DeliveryFigures figures = DeliveryFigures.over(finished);

    assertThat(figures.deployedRounds()).isEqualTo(2);
    assertThat(figures.rounds()).isEqualTo(5);
  }

  @Test
  void ranksStopsByCountAcrossTasksMostFrequentFirst() {
    List<FinishedTask> finished =
        List.of(
            FinishedTask.of(
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(sb -> sb.stopTally(Map.of(Trigger.MISS, 1, Trigger.ROUNDS, 2)))
                    .build(),
                HOUR),
            FinishedTask.of(
                "ABC-2",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                    .standing(sb -> sb.stopTally(Map.of(Trigger.MISS, 2)))
                    .build(),
                HOUR));

    DeliveryFigures figures = DeliveryFigures.over(finished);

    assertThat(figures.stopsByCount())
        .extracting(Map.Entry::getKey, Map.Entry::getValue)
        .containsExactly(tuple(Trigger.MISS, 3), tuple(Trigger.ROUNDS, 2));
  }
}
