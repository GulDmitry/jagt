package dev.jagt.orchestrator.job.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class BaseRedRecheckTest {

  private final FakeClock clock = new FakeClock();
  private final Verification verification = mock(Verification.class);
  private final List<Runnable> queued = new ArrayList<>();

  @TempDir private Path root;

  private StateService state;
  private BaseRedRecheck recheck;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    BaseRedRuns runs =
        new BaseRedRuns(
            verification,
            taskStops().withRoot(root).endings(state, clock),
            queued::add,
            new FakeJobFaults());
    recheck = new BaseRedRecheck(state, clock, runs);
  }

  @Test
  void handsDueRecheckToBackgroundAndRunsNoVerifyOnTick() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .work(wb ->
                wb.stop(
                    new TaskStop(
                        TaskStop.Trigger.BASE_RED,
                        clock.instant().minusMillis(1_000_000).toEpochMilli(),
                        "Cannot find module 'x'")))
            .build());

    recheck.recheck("ABC-42");

    verify(verification, never()).failures(any(), any());
    assertThat(queued).hasSize(1);
  }

  static Stream<Arguments> stopsLeftAlone() {
    return Stream.of(
        argumentSet(
            "a base red stop older than its window", TaskStop.Trigger.BASE_RED, 259_200_001L),
        argumentSet("a stop that is not base red", TaskStop.Trigger.UNCHANGED_FAILURE, 1_000_000L));
  }

  @ParameterizedTest
  @MethodSource("stopsLeftAlone")
  void handsNothingOverForStopTheHumanOwns(TaskStop.Trigger trigger, long agoMillis) {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .work(wb ->
                wb.stop(
                    new TaskStop(
                        trigger,
                        clock.instant().minusMillis(agoMillis).toEpochMilli(),
                        "Cannot find module 'x'")))
            .build());

    recheck.recheck("ABC-42");

    assertThat(queued).isEmpty();
  }

  static Stream<Arguments> beats() {
    return Stream.of(
        argumentSet("a stop inside its first beat", 100_000L, 0),
        argumentSet("a stop exactly one beat old", 900_000L, 1),
        argumentSet("a stop exactly as old as its window", 259_200_000L, 1),
        argumentSet("a stop past its first beat", 1_000_000L, 1));
  }

  @ParameterizedTest
  @MethodSource("beats")
  void handsOverOnceAtMostPerBeat(long agoMillis, int handedOver) {
    when(verification.failures(any(), any())).thenReturn(List.of("[proj] `npm test` exited 1"));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .work(wb ->
                wb.stop(
                    new TaskStop(
                        TaskStop.Trigger.BASE_RED,
                        clock.instant().minusMillis(agoMillis).toEpochMilli(),
                        "Cannot find module 'x'")))
            .build());

    recheck.recheck("ABC-42");
    List<Runnable> firstTick = List.copyOf(queued);
    queued.clear();
    firstTick.forEach(Runnable::run);
    recheck.recheck("ABC-42");

    assertThat(firstTick.size() + queued.size()).isEqualTo(handedOver);
  }
}
