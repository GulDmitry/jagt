package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

class JobRunnerTest {

  private final BackgroundJob job = mock(BackgroundJob.class, CALLS_REAL_METHODS);
  private final BoardStop boardStop = mock(BoardStop.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
  private final JobRun run =
      new JobRun(new JobFailures(LoggerFactory.getLogger(JobRunnerTest.class)));
  private final JobRunner runner =
      new JobRunner(
          new FakeClock(),
          new JobExecution(boardStop, new JobFaultBook(), mock(StateService.class)),
          events);

  JobRunnerTest() {
    when(job.id()).thenReturn("poll-reviews");
  }

  @Test
  void announcesRunStartsWhileRunningAndRunEndsOnceStopped() {
    List<Boolean> runningAtEvents = new ArrayList<>();
    doAnswer(
            _ -> {
              runningAtEvents.add(run.isRunning());
              return null;
            })
        .when(events)
        .publishEvent(new JobRunChanged("poll-reviews"));

    runner.guarded(job, run).run();

    assertThat(runningAtEvents).containsExactly(true, false);
  }

  @Test
  void announcesTheEndOfRunsThatThrew() {
    doThrow(new IllegalStateException("boom")).when(job).run();
    List<Boolean> runningAtEvents = new ArrayList<>();
    doAnswer(
            _ -> {
              runningAtEvents.add(run.isRunning());
              return null;
            })
        .when(events)
        .publishEvent(new JobRunChanged("poll-reviews"));

    runner.guarded(job, run).run();

    assertThat(runningAtEvents).containsExactly(true, false);
  }

  @Test
  void announcesNothingWhileTheBoardIsStopped() {
    when(boardStop.stopped()).thenReturn(true);

    runner.guarded(job, run).run();

    verifyNoInteractions(events);
  }
}
