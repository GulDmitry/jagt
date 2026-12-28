package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.job.reconcile.exhausted.TestExhaustedRowsBuilder.exhaustedRows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.jagt.orchestrator.flow.Stuck;
import dev.jagt.orchestrator.job.StuckLog;
import dev.jagt.orchestrator.job.reconcile.usage.UsageEffect;
import dev.jagt.orchestrator.job.usage.RateLimitEnding;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ReconcileEffectsStuckTest {

  @Test
  void aStuckReadingIsRecordedOnceForItsTask() {
    StuckLog stuckLog = mock(StuckLog.class);
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    Stuck stuck = new Stuck(Stuck.Reason.NO_CEILING, Stuck.NO_CEILING_NAME);
    ReconcileEffects effects =
        reconcileEffects(mock(StateService.class))
            .build(List.of(), mock(TaskStops.class), mock(RateLimitEnding.class), stuckLog);

    effects.stuck("ABC-42", task, Optional.of(stuck));

    verify(stuckLog).recordOnce("ABC-42", task, stuck);
  }

  @Test
  void aTaskOverItsBudgetIsHandedToTheUsageEffect() {
    UsageEffect usage = mock(UsageEffect.class);
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    ReconcileEffects effects =
        new ReconcileEffects(
            List.of(),
            mock(TaskStops.class),
            exhaustedRows(mock(StateService.class)).build(),
            usage,
            mock(StuckLog.class));

    effects.overBudget("ABC-42", task);

    verify(usage).overBudget("ABC-42", task);
  }

  @Test
  void noStuckReadingRecordsNothing() {
    StuckLog stuckLog = mock(StuckLog.class);
    ReconcileEffects effects =
        reconcileEffects(mock(StateService.class))
            .build(List.of(), mock(TaskStops.class), mock(RateLimitEnding.class), stuckLog);

    effects.stuck(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
        Optional.empty());

    verifyNoInteractions(stuckLog);
  }
}
