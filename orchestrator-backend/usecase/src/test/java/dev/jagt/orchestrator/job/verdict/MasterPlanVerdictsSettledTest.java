package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterPlanVerdictsBuilder.masterPlanVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterPlanVerdictsSettledTest {

  @TempDir private Path root;

  @Test
  void doesNothingWithPlanVerdictItSettledOnEarlierTick() throws Exception {
    TestMasterPlanVerdictsBuilder plans = masterPlanVerdicts().withRoot(root);
    MasterVerdict planHolds = plans.planHolds();
    TaskState plainPlan = plans.plainPlan();
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-1", plainPlan);
    SessionRelay sessions = mock(SessionRelay.class);
    MasterDecisions decisions = mock(MasterDecisions.class);
    when(decisions.settled(plainPlan, planHolds.round())).thenReturn(true);
    MasterPlanVerdicts verdicts = plans.build(state, sessions, mock(), mock(), decisions, mock());

    Acted acted = verdicts.holds("ABC-1", plainPlan, planHolds, plans.acting());

    assertThat(acted.didMove()).isFalse();
    verify(decisions, never()).returned(any(), anyInt(), any());
    verify(sessions, never()).writeTaskContext(anyString(), anyString());
  }
}
