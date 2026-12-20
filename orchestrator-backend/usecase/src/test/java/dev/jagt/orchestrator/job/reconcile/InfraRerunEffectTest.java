package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestArmedInfraTaskBuilder.armedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class InfraRerunEffectTest {

  @TempDir private Path root;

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
}
