package dev.jagt.orchestrator.job.refine.source;

import static dev.jagt.orchestrator.command.master.TestMovedByTaskBuilder.doneAfterMoveTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class UndoneVerdictsSourceTest {

  private final FinishedTasks finished = mock(FinishedTasks.class);
  private final UndoneVerdictsSource source = new UndoneVerdictsSource(finished);

  @Test
  @Tag("scenario:refine/master-disagreements-are-recorded")
  void collectsWhatYouRevertedAfterItPassedAndWhatYouDeployedAfterItFailed() {
    when(finished.all())
        .thenReturn(
            List.of(
                FinishedTask.of(
                    "ABC-2",
                    doneAfterMoveTo(TaskStatus.DEPLOYED, ActionOrigin.BOARD).build(),
                    20L,
                    "not ready"),
                FinishedTask.of(
                    "ABC-1",
                    doneAfterMoveTo(TaskStatus.REVERTED, ActionOrigin.BOARD).build(),
                    10L,
                    "ready"),
                FinishedTask.of(
                    "ABC-3",
                    doneAfterMoveTo(TaskStatus.DEPLOYED, ActionOrigin.BOARD).build(),
                    30L,
                    "ready")));

    assertThat(source.since(0))
        .extracting(RefineItem::task, RefineItem::subject, RefineItem::at)
        .containsExactly(
            tuple("ABC-1", "passed then reverted", 10L),
            tuple("ABC-2", "failed then deployed", 20L));
  }

  @Test
  @Tag("scenario:refine/master-disagreements-are-recorded")
  void collectsNothingFinishedAtOrBeforeTheCursor() {
    when(finished.all())
        .thenReturn(
            List.of(
                FinishedTask.of(
                    "ABC-1",
                    doneAfterMoveTo(TaskStatus.REVERTED, ActionOrigin.BOARD).build(),
                    10L,
                    "ready")));

    assertThat(source.since(10)).isEmpty();
  }

  @Test
  @Tag("scenario:refine/a-disagreement-names-the-brief-it-ran-under")
  void namesTheMasterBriefTheVerdictWasGivenUnderWhereTheRowIsStamped() {
    FinishedTask stamped =
        FinishedTask.of(
                "ABC-1",
                doneAfterMoveTo(TaskStatus.REVERTED, ActionOrigin.BOARD).build(),
                10L,
                "ready")
            .withStamp(new FinishedTask.Stamp(Map.of("master", "3f2a9c1b0d4e"), null));
    when(finished.all()).thenReturn(List.of(stamped));

    assertThat(source.since(0))
        .extracting(RefineItem::subject)
        .containsExactly("passed then reverted (master brief 3f2a9c1b0d4e)");
  }
}
