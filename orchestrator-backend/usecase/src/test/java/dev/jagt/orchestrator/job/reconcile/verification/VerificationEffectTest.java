package dev.jagt.orchestrator.job.reconcile.verification;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.job.stop.BaseRedRecheck;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class VerificationEffectTest {

  @TempDir private Path root;

  static Stream<Arguments> movedOn() {
    return Stream.of(
        argumentSet("a verdict landed first", TaskStatus.REVIEW_PENDING, 0L),
        argumentSet("a later stay at the status", TaskStatus.VERIFYING, 1L));
  }

  @ParameterizedTest
  @MethodSource("movedOn")
  void handBackIsSkippedWhereTheTaskMovedPastTheStayItWasDecidedOn(TaskStatus status, long later) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", status).build());
    long since = state.task("ABC-42").orElseThrow().standing().statusSince();
    AgentStatusReports statusReports = mock(AgentStatusReports.class);
    VerificationEffect effect =
        new VerificationEffect(
            statusReports, state, mock(RepeatedFailure.class), mock(BaseRedRecheck.class));

    effect.handBack("ABC-42", since - later);

    verify(statusReports, never()).verified(anyBoolean(), anyString(), anyString());
  }
}
