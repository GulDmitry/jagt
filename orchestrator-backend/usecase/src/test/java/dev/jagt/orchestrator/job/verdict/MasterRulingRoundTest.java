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

class MasterRulingRoundTest {

  private final MasterVerdicts verdicts = mock(MasterVerdicts.class);
  private final MasterPlanVerdicts plans = mock(MasterPlanVerdicts.class);
  private final MasterRuling ruling = new MasterRuling(verdicts, plans);
  private final MasterVerdict ready =
      new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 1, "");

  @Test
  void theReadyVerdictOnRoundIsShippedByTheRoundVerdicts() {
    ArbiterConfig acting = new ArbiterConfig("act", null, null, List.of(), null);
    TaskState round = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(verdicts.act("ABC-1", round, ready, acting)).thenReturn(Acted.moved());

    Acted acted = ruling.act("ABC-1", round, ready, acting);

    assertThat(acted.didMove()).isTrue();
    verify(plans, never()).holds("ABC-1", round, ready, acting);
  }

  @Test
  void theReadyVerdictOnRoundTheHumanKeepsToShipIsStillTheRoundVerdicts() {
    ArbiterConfig keepingShip = new ArbiterConfig("act", null, null, List.of("ship"), null);
    TaskState round = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(verdicts.act("ABC-1", round, ready, keepingShip)).thenReturn(Acted.moved());

    Acted acted = ruling.act("ABC-1", round, ready, keepingShip);

    assertThat(acted.didMove()).isTrue();
    verify(plans, never()).holds("ABC-1", round, ready, keepingShip);
  }

  @Test
  void theReadyVerdictOnPlanTheHumanKeepsIsRecordedByThePlanVerdicts() {
    ArbiterConfig keepingPlan = new ArbiterConfig("act", null, null, List.of("plan"), null);
    TaskState plan = TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING).build();
    when(plans.holds("ABC-1", plan, ready, keepingPlan)).thenReturn(Acted.moved());

    Acted acted = ruling.act("ABC-1", plan, ready, keepingPlan);

    assertThat(acted.didMove()).isTrue();
    verify(verdicts, never()).act("ABC-1", plan, ready, keepingPlan);
  }
}
