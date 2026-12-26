package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestArmedInfraTaskBuilder.armedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class InfraRerunEffectUnlistableJobsTest {

  @TempDir private Path root;

  @ParameterizedTest
  @MethodSource("unlistableJobs")
  @Tag("scenario:infra-wait/the-re-run-is-refused")
  void stopsOnlyWhereTheHostWasReachedAndFailedToListTheJobs(
      Reading<List<FailedJob>> failedJobs, boolean stopped) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", armedTask().build());
    CodeHost host = mock(CodeHost.class);
    when(host.failedJobs("shop", "https://host.invalid/p/1")).thenReturn(failedJobs);
    FakeClock clock = new FakeClock();
    TaskStops stops = taskStops().withRoot(root).build(state, clock);
    InfraRerunEffect effect =
        new InfraRerunEffect(
            new InfraRetries(state, InfraWaitProperties.defaults(), clock),
            new InfraRetryReads(state),
            host,
            stops);

    effect.retry("ABC-42");

    assertThat(stops.standing("ABC-42", TaskStop.Trigger.INFRA)).isEqualTo(stopped);
  }

  static Stream<Arguments> unlistableJobs() {
    return Stream.of(
        Arguments.of(new Reading.Unreadable<>(Observation.Cause.UNREACHED), false),
        Arguments.of(new Reading.Refused<>("glab"), false),
        Arguments.of(new Reading.Unreadable<>(Observation.Cause.FAILED), true),
        Arguments.of(new Reading.Gone<>(), true));
  }
}
