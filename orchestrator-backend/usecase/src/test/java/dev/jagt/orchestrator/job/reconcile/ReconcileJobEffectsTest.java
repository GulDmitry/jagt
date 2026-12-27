package dev.jagt.orchestrator.job.reconcile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.job.StepClocks;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReconcileJobEffectsTest {

  private final Reconciliations flow = mock(Reconciliations.class);
  private final ReconcileEffects effects = mock(ReconcileEffects.class);
  private final TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
  private ReconcileJob job;

  @BeforeEach
  void jobOverFlowThatLandedNothing() {
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    job =
        new ReconcileJob(
            flow,
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            mock(NewToShip.class),
            effects);
  }

  @Test
  void checksTheSpendAndSettlesTheEffectsOfAnUnstoppedTask() {
    when(flow.reconcile(eq("ABC-42"), any(), any(), any()))
        .thenReturn(
            new Reconciliations.Reconciled(
                Optional.empty(), new Decision.Stay(), Optional.empty()));

    job.run("ABC-42", task);

    verify(effects).overBudget("ABC-42", task);
    verify(effects).settle("ABC-42");
  }

  @Test
  void logsTheStatusTheFactsLanded() {
    when(flow.reconcile(eq("ABC-42"), any(), any(), any()))
        .thenReturn(
            new Reconciliations.Reconciled(
                Optional.of(new FlowReports.Landed(TaskStatus.IN_PROGRESS, TaskStatus.VERIFYING)),
                new Decision.Stay(),
                Optional.empty()));

    try (FakeLogCapture log = new FakeLogCapture(ReconcileJob.class)) {
      job.run("ABC-42", task);

      assertThat(log.events())
          .extracting(ILoggingEvent::getMessage)
          .containsExactly("status landed from facts");
    }
  }
}
