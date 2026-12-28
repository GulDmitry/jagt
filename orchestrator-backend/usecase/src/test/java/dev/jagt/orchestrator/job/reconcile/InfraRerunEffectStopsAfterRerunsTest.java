package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.job.reconcile.TestInfraHostBuilder.infraHost;
import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InfraRerunEffectStopsAfterRerunsTest {

  @TempDir private Path root;

  @Test
  void aPipelineDeadOnInfrastructureIsRerunTwiceThenStopsInfra() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("failed").build()));
    TestInfraHostBuilder infra = infraHost();
    CodeHost host = mock(CodeHost.class);
    when(host.failedJobs("shop", infra.pipelineUrl())).thenReturn(infra.infraFailure());
    when(host.retryFailed("shop", infra.pipelineUrl())).thenReturn(infra.pendingRetry());
    FakeClock clock = new FakeClock();
    InfraRetries retries = new InfraRetries(state, InfraWaitProperties.defaults(), clock);
    TaskStops stops = taskStops().withRoot(root).build(state, clock);
    ReconcileEffects effects =
        reconcileEffects(state)
            .build(
                List.of(new InfraRerunEffect(retries, new InfraRetryReads(state), host, stops)),
                stops);
    Reconciliations flow = flowReports().reconciliations(state, clock);
    Budgets budgets = Budgets.uniform(Duration.ofMinutes(10)).withInfraRerun(Duration.ZERO);

    retries.arm(
        new TaskProject("ABC-42", "shop"),
        "https://host.invalid/p/1",
        "unit-tests",
        "runner_system_failure");
    clock.advance(Duration.ofMinutes(6));
    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        0);
    retries.arm(
        new TaskProject("ABC-42", "shop"),
        "https://host.invalid/p/1",
        "unit-tests",
        "runner_system_failure");
    clock.advance(Duration.ofMinutes(16));
    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        0);
    retries.arm(
        new TaskProject("ABC-42", "shop"),
        "https://host.invalid/p/1",
        "unit-tests",
        "runner_system_failure");
    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        0);

    verify(host, times(2)).retryFailed("shop", "https://host.invalid/p/1");
    assertThat(stops.standing("ABC-42", TaskStop.Trigger.INFRA)).isTrue();
  }
}
