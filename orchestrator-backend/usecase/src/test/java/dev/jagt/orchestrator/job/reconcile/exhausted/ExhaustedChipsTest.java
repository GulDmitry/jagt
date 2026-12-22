package dev.jagt.orchestrator.job.reconcile.exhausted;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.role.HeaderChips.HeaderChip;
import dev.jagt.orchestrator.service.role.HeaderChips.Kind;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Work;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExhaustedChipsTest {

  private final StateService state = mock(StateService.class);

  @Test
  void oneBadChipNamesEveryStuckTaskWithItsCauseAndItsEnd() {
    ToldOnce told = ToldOnce.none().with(ToldOnce.Kind.EXHAUSTED, "SESSION_TURN:SILENT");
    TaskState silent =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(work -> work.stop(new TaskStop(TaskStop.Trigger.SILENT, 5, "session silent")))
            .build()
            .withRound(round -> round.withTold(told));
    TaskState unread =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .work(work -> work.stop(new TaskStop(TaskStop.Trigger.CHECKS, 9, "checks unread")))
            .build()
            .withRound(round -> round.withTold(told));
    when(state.tasks()).thenReturn(Map.of("ABC-43", unread, "ABC-42", silent));

    HeaderChip chip = new ExhaustedChips(state).chips().getFirst();

    assertThat(chip.key()).isEqualTo("tasks-stuck");
    assertThat(chip.kind()).isEqualTo(Kind.BAD);
    assertThat(chip.at()).isEqualTo(5L);
    assertThat(chip.detail())
        .startsWith("ABC-42: session silent. ")
        .contains(TaskStop.Trigger.SILENT.next())
        .contains("\nABC-43: checks unread. ");
  }

  @Test
  void noChipForTaskWhoseStopEndedAlthoughItsMarkRemains() {
    TaskState lifted =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(work -> work.stop(new TaskStop(TaskStop.Trigger.SILENT, 5, "session silent")))
            .build()
            .withRound(round ->
                round.withTold(
                    ToldOnce.none().with(ToldOnce.Kind.EXHAUSTED, "SESSION_TURN:SILENT")))
            .withWork(Work::lifted);
    when(state.tasks()).thenReturn(Map.of("ABC-42", lifted));

    assertThat(new ExhaustedChips(state).chips()).isEmpty();
  }

  @Test
  void noChipForStoppedTaskNoSpentPolicyMarked() {
    TaskState paused =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(work -> work.stop(new TaskStop(TaskStop.Trigger.PAUSE, 5, "you paused it")))
            .build();
    when(state.tasks()).thenReturn(Map.of("ABC-42", paused));

    assertThat(new ExhaustedChips(state).chips()).isEmpty();
  }
}
