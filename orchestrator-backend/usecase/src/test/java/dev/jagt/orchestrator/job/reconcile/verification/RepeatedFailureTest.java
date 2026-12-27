package dev.jagt.orchestrator.job.reconcile.verification;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RepeatedFailureTest {

  @TempDir private Path root;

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
    RepeatedFailure failure =
        new RepeatedFailure(
            verification, stops, mock(StandingClaims.class), mock(WorktreeContainers.class));

    failure.stop("ABC-42", state.task("ABC-42").orElseThrow());

    TaskStop stop = state.task("ABC-42").orElseThrow().work().stop();
    assertThat(Objects.requireNonNull(stop).trigger()).isEqualTo(trigger);
    assertThat(stop.evidence()).contains(named).doesNotContain(absent);
  }

  static Stream<Arguments> standings() {
    Probe failed =
        Probe.specified(Probe.Kind.COMMAND, List.of("./gradlew", "test"), 0).probed(false, "red");
    Probe passed =
        Probe.specified(Probe.Kind.COMMAND, List.of("./gradlew", "check"), 0).probed(true, "ok");
    return Stream.of(
        argumentSet(
            "no probe failed",
            List.of(passed),
            "handed back the tree its verification failed on: the project's verify command"),
        argumentSet(
            "one probe failed",
            List.of(passed, failed),
            "handed back the tree its verification failed on: command ./gradlew test"));
  }

  @ParameterizedTest
  @MethodSource("standings")
  void unchangedFailureNamesTheFailedProbesElseTheVerifyCommand(
      List<Probe> probes, String evidence) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        state
            .reducer()
            .gates()
            .told(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
                    .gate(gb -> gb.probes(probes))
                    .build(),
                ToldOnce.Kind.VERIFY_FAILED,
                "tree-1"));
    TaskStops stops = taskStops().withRoot(root).build(state, new FakeClock());
    Verification verification = mock(Verification.class);
    when(verification.failingOutsideTheDiff(any(), anyString())).thenReturn(List.of());
    RepeatedFailure failure =
        new RepeatedFailure(
            verification, stops, mock(StandingClaims.class), mock(WorktreeContainers.class));

    failure.stop("ABC-42", state.task("ABC-42").orElseThrow());

    TaskStop stop = state.task("ABC-42").orElseThrow().work().stop();
    assertThat(Objects.requireNonNull(stop).evidence()).isEqualTo(evidence);
  }
}
