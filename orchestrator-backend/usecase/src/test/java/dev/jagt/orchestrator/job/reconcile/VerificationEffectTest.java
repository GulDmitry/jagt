package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.VerificationBeat;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class VerificationEffectTest {

  @TempDir private Path root;

  static Stream<Arguments> silences() {
    return Stream.of(
        argumentSet("a verification lost to a restart waits for its next run", 11, 0, 0),
        argumentSet("a verification silent twice hands back naming it did not run", 11, 11, 1),
        argumentSet("a verification within its deadline is left alone", 9, 0, 0));
  }

  @ParameterizedTest
  @MethodSource("silences")
  void verificationSilentTwicePastItsDeadlineHandsBackNamingItDidNotRun(
      int firstMinutes, int secondMinutes, int handBacks) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    FakeClock clock = new FakeClock();
    state.reduce("ABC-42", (_, task) -> VerificationBeat.started(task, clock.millis()));
    long since = state.task("ABC-42").orElseThrow().standing().statusSince();
    AgentStatusReports statusReports = mock(AgentStatusReports.class);
    TaskStops stops = taskStops().withRoot(root).build(state, clock);
    ReconcileEffects effects =
        new ReconcileEffects(
            List.of(
                new VerificationEffect(
                    new VerificationStops(mock(Verification.class), stops, state),
                    statusReports,
                    state)),
            stops);
    Reconciliations flow = flowReports().reconciliations(state, clock);
    Budgets budgets = Budgets.uniform(Duration.ofMinutes(10));
    clock.advance(Duration.ofMinutes(firstMinutes));
    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        since);
    clock.advance(Duration.ofMinutes(secondMinutes));

    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        since);

    verify(statusReports, times(handBacks))
        .verified(eq(true), contains("verification did not run"), eq("ABC-42"));
  }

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
            new VerificationStops(
                mock(Verification.class),
                taskStops().withRoot(root).build(state, new FakeClock()),
                state),
            statusReports,
            state);

    effect.handBack("ABC-42", since - later);

    verify(statusReports, never()).verified(anyBoolean(), anyString(), anyString());
  }

  static Stream<Arguments> repeats() {
    List<String> ten = List.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j");
    List<String> twelve = List.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l");
    return Stream.of(
        argumentSet(
            "a repeated failure",
            List.of(),
            TaskStop.Trigger.UNCHANGED_FAILURE,
            "BUILD FAILED",
            "src/"),
        argumentSet(
            "a red base",
            List.of("src/Base.java", "src/Other.java"),
            TaskStop.Trigger.BASE_RED,
            "src/Base.java, src/Other.java",
            "more"),
        argumentSet("ten files of a red base", ten, TaskStop.Trigger.BASE_RED, "i, j", "more"),
        argumentSet(
            "twelve files of a red base",
            twelve,
            TaskStop.Trigger.BASE_RED,
            "i, j, +2 more",
            "k,"));
  }

  @ParameterizedTest
  @MethodSource("repeats")
  void failureOnTheTreeAlreadyFailedStopsNamingAtMostTenFilesOfTheRedBase(
      List<String> files, TaskStop.Trigger trigger, String named, String absent) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        state
            .reducer()
            .gates()
            .told(
                state
                    .reducer()
                    .gates()
                    .told(
                        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(),
                        ToldOnce.Kind.VERIFY_FAILED,
                        "tree-1"),
                ToldOnce.Kind.VERIFY_OUTPUT,
                "[proj] `./gradlew test` exited 1\nBUILD FAILED"));
    TaskStops stops = taskStops().withRoot(root).build(state, new FakeClock());
    Verification verification = mock(Verification.class);
    when(verification.failingOutsideTheDiff(any(), anyString())).thenReturn(files);
    VerificationEffect effect =
        new VerificationEffect(
            new VerificationStops(verification, stops, state),
            mock(AgentStatusReports.class),
            state);

    effect.repeated("ABC-42");

    TaskStop stop = state.task("ABC-42").orElseThrow().work().stop();
    assertThat(Objects.requireNonNull(stop).trigger()).isEqualTo(trigger);
    assertThat(stop.evidence()).contains(named).doesNotContain(absent);
  }
}
