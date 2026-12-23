package dev.jagt.orchestrator.job.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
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
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BaseRedRecheckJobTest {

  private final Clock clock = Clock.fixed(Instant.ofEpochMilli(400_000_000), ZoneOffset.UTC);
  private final Verification verification = mock(Verification.class);

  @TempDir private Path root;

  private StateService state;
  private BaseRedRecheckJob job;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    job =
        new BaseRedRecheckJob(
            verification, taskStops().withRoot(root).endings(state, clock), clock);
  }

  @Test
  void endsBaseRedStopWhenTheVerifyCommandPassesAgain() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .work(wb ->
                wb.stop(
                    new TaskStop(TaskStop.Trigger.BASE_RED, 399_000_000, "Cannot find module 'x'")))
            .build());
    when(verification.failures(any(), any())).thenReturn(List.of());

    job.runOn(state.tasks());

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
  }

  @Test
  void keepsBaseRedStopWhileTheVerifyCommandStillFails() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .work(wb ->
                wb.stop(
                    new TaskStop(TaskStop.Trigger.BASE_RED, 399_000_000, "Cannot find module 'x'")))
            .build());
    when(verification.failures(any(), any())).thenReturn(List.of("[proj] `npm test` exited 1"));

    job.runOn(state.tasks());

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isTrue();
  }

  @Test
  void runsTheVerifyCommandAgainOnTheTreeItFailedOnWhenTheStopEnds() {
    state.putTask(
        "ABC-42",
        state
            .reducer()
            .gates()
            .told(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
                    .work(wb ->
                        wb.stop(
                            new TaskStop(
                                TaskStop.Trigger.BASE_RED, 399_000_000, "Cannot find module 'x'")))
                    .build(),
                ToldOnce.Kind.VERIFY_FAILED,
                "tree-4f2a9c1"));
    when(verification.failures(any(), any())).thenReturn(List.of());

    job.runOn(state.tasks());

    assertThat(
            state
                .task("ABC-42")
                .orElseThrow()
                .round()
                .toldOrNone()
                .said(ToldOnce.Kind.VERIFY_FAILED, "tree-4f2a9c1"))
        .isFalse();
  }

  @Test
  void leavesBaseRedStopOlderThanItsWindowToTheHuman() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .work(
                wb -> wb.stop(new TaskStop(TaskStop.Trigger.BASE_RED, 1, "Cannot find module 'x'")))
            .build());

    job.runOn(state.tasks());

    verify(verification, never()).failures(any(), any());
    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isTrue();
  }

  @Test
  void neverRunsTheVerifyCommandForStopsThatAreNotBaseRed() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .work(wb ->
                wb.stop(
                    new TaskStop(
                        TaskStop.Trigger.UNCHANGED_FAILURE, 399_000_000, "Cannot find module 'x'")))
            .build());

    job.runOn(state.tasks());

    verify(verification, never()).failures(any(), any());
  }
}
