package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile.ArbiterConfig;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import org.junit.jupiter.api.Test;

class MasterRulingTest {

  private final MasterVerdicts verdicts = mock(MasterVerdicts.class);
  private final MasterPlanVerdicts plans = mock(MasterPlanVerdicts.class);
  private final MasterRuling ruling = new MasterRuling(verdicts, plans);
  private final ArbiterConfig config = ArbiterConfig.defaults();

  @Test
  void theReadyVerdictOnPendingPlanIsLeftToThePlanVerdicts() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING).build();
    MasterVerdict ready =
        new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 1, "");
    when(plans.holds("ABC-1", task, ready, config)).thenReturn(Acted.moved());

    Acted acted = ruling.act("ABC-1", task, ready, config);

    assertThat(acted.didMove()).isTrue();
    verify(verdicts, never()).act("ABC-1", task, ready, config);
  }

  @Test
  void theVerdictThatIsNotReadyIsTheRoundsEvenWherePlanWaits() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING).build();
    MasterVerdict notReady =
        new MasterVerdict(ReviewKind.NOT_READY, List.of(), List.of(), List.of(), 1, "");
    when(verdicts.act("ABC-1", task, notReady, config)).thenReturn(Acted.moved());

    Acted acted = ruling.act("ABC-1", task, notReady, config);

    assertThat(acted.didMove()).isTrue();
    verify(plans, never()).holds("ABC-1", task, notReady, config);
  }
}
