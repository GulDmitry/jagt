package dev.jagt.orchestrator.job.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BaseRedRunsTest {

  private final FakeClock clock = new FakeClock();
  private final Verification verification = mock(Verification.class);
  private final FakeJobFaults faults = new FakeJobFaults();
  private final List<Runnable> queued = new ArrayList<>();

  @TempDir private Path root;

  private StateService state;
  private BaseRedRuns runs;
  private TaskState stopped;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    runs =
        new BaseRedRuns(
            verification, taskStops().withRoot(root).endings(state, clock), queued::add, faults);
    stopped =
        state
            .reducer()
            .gates()
            .told(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
                    .work(wb ->
                        wb.stop(
                            new TaskStop(
                                TaskStop.Trigger.BASE_RED,
                                clock.instant().minusMillis(1_000_000).toEpochMilli(),
                                "Cannot find module 'x'")))
                    .build(),
                ToldOnce.Kind.VERIFY_FAILED,
                "tree-4f2a9c1");
    state.putTask("ABC-42", stopped);
  }

  @Test
  void endsBaseRedStopAndForgetsTheFailedTreeWhenTheVerifyCommandPassesAgain() {
    when(verification.failures(any(), any())).thenReturn(List.of());

    runs.start("ABC-42", stopped);
    queued.forEach(Runnable::run);

    TaskState after = state.task("ABC-42").orElseThrow();
    assertThat(after.work().stopped()).isFalse();
    assertThat(after.round().toldOrNone().said(ToldOnce.Kind.VERIFY_FAILED, "tree-4f2a9c1"))
        .isFalse();
  }

  @Test
  void keepsBaseRedStopWhileTheVerifyCommandStillFails() {
    when(verification.failures(any(), any())).thenReturn(List.of("[proj] `npm test` exited 1"));

    runs.start("ABC-42", stopped);
    queued.forEach(Runnable::run);

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isTrue();
  }

  @Test
  void startsOneRunPerTaskWhileItsRunIsInFlight() {
    boolean first = runs.start("ABC-42", stopped);
    boolean second = runs.start("ABC-42", stopped);

    assertThat(first).isTrue();
    assertThat(second).isFalse();
    assertThat(queued).hasSize(1);
  }

  @Test
  @Tag("scenario:task-stops/the-base-turns-green")
  void logsTheStopVoidedByTheReadWithItsRef() {
    when(verification.failures(any(), any())).thenReturn(List.of());
    try (FakeLogCapture log = new FakeLogCapture(BaseRedRuns.class)) {
      runs.start("ABC-42", stopped);
      queued.forEach(Runnable::run);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getMessage()).isEqualTo("stop voided by read");
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("task=ABC-42", "ref=verify command");
          });
    }
  }

  @Test
  @Tag("scenario:task-stops/a-due-recheck-never-holds-the-tick")
  void startsNothingAndFreesTheTaskWhenTheExecutorRefusesTheRun() {
    BaseRedRuns refused =
        new BaseRedRuns(
            verification,
            taskStops().withRoot(root).endings(state, clock),
            _ -> {
              throw new RejectedExecutionException("pool full");
            },
            faults);

    boolean started = refused.start("ABC-42", stopped);

    assertThat(started).isFalse();
  }

  @Test
  void startsAnotherRunOnceTheRunBeforeEnded() {
    when(verification.failures(any(), any())).thenReturn(List.of("[proj] `npm test` exited 1"));
    runs.start("ABC-42", stopped);
    queued.forEach(Runnable::run);
    queued.clear();

    boolean again = runs.start("ABC-42", stopped);

    assertThat(again).isTrue();
  }

  @Test
  void booksFailedVerifyAndKeepsStopAndFreesTask() {
    when(verification.failures(any(), any())).thenThrow(new PortFailure("host unreachable"));
    runs.start("ABC-42", stopped);
    queued.forEach(Runnable::run);
    queued.clear();

    boolean again = runs.start("ABC-42", stopped);

    assertThat(faults.causes()).hasSize(1);
    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isTrue();
    assertThat(again).isTrue();
  }
}
