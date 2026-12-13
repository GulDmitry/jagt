package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.job.reconcile.TestArmedInfraTaskBuilder.armedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class InfraRerunEffectTest {

  @TempDir private Path root;

  @Test
  void aPipelineDeadOnInfrastructureIsRerunTwiceThenStopsInfra() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .checks(c -> c.pipelineStatus("failed"))
            .build());
    CodeHost host = mock(CodeHost.class);
    when(host.failedJobs("shop", "https://host.invalid/p/1"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    List.of(new FailedJob("1", "unit-tests", "runner_system_failure", true))),
                TokenUsage.NONE));
    when(host.retryFailed("shop", "https://host.invalid/p/1"))
        .thenReturn(new Answer<>(Optional.of("pending"), TokenUsage.NONE));
    FakeClock clock = new FakeClock();
    InfraRetries retries = new InfraRetries(state, InfraWaitProperties.defaults(), clock);
    TaskStops stops = taskStops().withRoot(root).build(state, clock);
    ReconcileEffects effects =
        new ReconcileEffects(
            List.of(new InfraRerunEffect(retries, new InfraRetryReads(state), host, stops)), stops);
    Reconciliations flow = flowReports().reconciliations(state, clock);
    Budgets budgets = Budgets.uniform(Duration.ofMinutes(10)).withInfraRerun(Duration.ZERO);

    retries.arm(
        "ABC-42", "shop", "https://host.invalid/p/1", "unit-tests", "runner_system_failure");
    clock.advance(Duration.ofMinutes(6));
    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        0);
    retries.arm(
        "ABC-42", "shop", "https://host.invalid/p/1", "unit-tests", "runner_system_failure");
    clock.advance(Duration.ofMinutes(16));
    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        0);
    retries.arm(
        "ABC-42", "shop", "https://host.invalid/p/1", "unit-tests", "runner_system_failure");
    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        0);

    verify(host, times(2)).retryFailed("shop", "https://host.invalid/p/1");
    assertThat(stops.standing("ABC-42", TaskStop.Trigger.INFRA)).isTrue();
  }

  @ParameterizedTest
  @CsvSource({"true, 'unit-tests: runner_system_failure, 1 reruns'", "false, generic"})
  void evidenceNamesTheJobAndReasonOfTheRerunsSentElseTheStopsOwn(boolean sent, String expected) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", armedTask().withSent(sent).build());
    FakeClock clock = new FakeClock();
    InfraRerunEffect effect =
        new InfraRerunEffect(
            new InfraRetries(state, InfraWaitProperties.defaults(), clock),
            new InfraRetryReads(state),
            mock(CodeHost.class),
            taskStops().withRoot(root).build(state, clock));

    String evidence =
        effect.evidence("ABC-42", new TaskStop(TaskStop.Trigger.INFRA, 5_000, "generic"));

    assertThat(evidence).isEqualTo(expected);
  }

  @ParameterizedTest
  @MethodSource("hostAnswersLeavingNothingToResend")
  void armedRetryIsClearedAndNotSentWhereNothingIsLeftToResend(
      String pipelineStatus, Answer<List<FailedJob>> failedJobs) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", armedTask().withPipelineStatus(pipelineStatus).build());
    CodeHost host = mock(CodeHost.class);
    when(host.failedJobs("shop", "https://host.invalid/p/1")).thenReturn(failedJobs);
    FakeClock clock = new FakeClock();
    InfraRerunEffect effect =
        new InfraRerunEffect(
            new InfraRetries(state, InfraWaitProperties.defaults(), clock),
            new InfraRetryReads(state),
            host,
            taskStops().withRoot(root).build(state, clock));

    effect.retry("ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().checks().infraRetries()).isEmpty();
    verify(host, never()).retryFailed("shop", "https://host.invalid/p/1");
  }

  static Stream<Arguments> hostAnswersLeavingNothingToResend() {
    return Stream.of(
        Arguments.of(
            "passed",
            new Answer<>(
                Optional.of(
                    List.of(new FailedJob("1", "unit-tests", "runner_system_failure", true))),
                TokenUsage.NONE)),
        Arguments.of(
            "failed",
            new Answer<>(
                Optional.of(List.of(new FailedJob("1", "unit-tests", "script_failure", false))),
                TokenUsage.NONE)));
  }

  @ParameterizedTest
  @MethodSource("sendOutcomes")
  void rerunSentIsRecordedAndRerunRefusedStopsTheTask(
      Answer<List<FailedJob>> failedJobs,
      Answer<String> sendAnswer,
      boolean recordedSent,
      boolean stopped) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", armedTask().build());
    CodeHost host = mock(CodeHost.class);
    when(host.failedJobs("shop", "https://host.invalid/p/1")).thenReturn(failedJobs);
    when(host.retryFailed("shop", "https://host.invalid/p/1")).thenReturn(sendAnswer);
    FakeClock clock = new FakeClock();
    TaskStops stops = taskStops().withRoot(root).build(state, clock);
    InfraRerunEffect effect =
        new InfraRerunEffect(
            new InfraRetries(state, InfraWaitProperties.defaults(), clock),
            new InfraRetryReads(state),
            host,
            stops);

    effect.retry("ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().checks().infraRetries())
        .extracting(InfraRetry::sent)
        .containsExactly(recordedSent);
    assertThat(stops.standing("ABC-42", TaskStop.Trigger.INFRA)).isEqualTo(stopped);
  }

  static Stream<Arguments> sendOutcomes() {
    Answer<List<FailedJob>> infraJobs =
        new Answer<>(
            Optional.of(List.of(new FailedJob("1", "unit-tests", "runner_system_failure", true))),
            TokenUsage.NONE);
    return Stream.of(
        Arguments.of(infraJobs, new Answer<>(Optional.of("pending"), TokenUsage.NONE), true, false),
        Arguments.of(
            infraJobs, Answer.failed(TokenUsage.NONE, "pipeline cannot be retried"), false, true));
  }
}
