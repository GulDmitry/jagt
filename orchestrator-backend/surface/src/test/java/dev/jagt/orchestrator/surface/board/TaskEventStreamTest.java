package dev.jagt.orchestrator.surface.board;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.job.scheduler.JobRunChanged;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class TaskEventStreamTest {

  private final TaskScheduler scheduler = mock(TaskScheduler.class);
  private final ScheduledExecutorService broadcaster = mock(ScheduledExecutorService.class);
  private final ArgumentCaptor<Runnable> queued = ArgumentCaptor.captor();
  private final TaskEventStream stream =
      new TaskEventStream(new FakeClock(), scheduler, broadcaster);
  private final TaskEventStream spiedStream = spy(stream);

  @Test
  void handsTheBroadcastOffInsteadOfWritingOnTheThreadThatChangedTheState() {
    try (var context = new AnnotationConfigApplicationContext()) {
      context.registerBean(TaskEventStream.class, () -> stream);
      context.refresh();
      stream.open();

      context.publishEvent(new StateWritten(Map.of(), Map.of()));

      verify(broadcaster).execute(any());
    }
  }

  @Test
  void broadcastsWhenJobRunsStartOrEndThoughNoStateWasWritten() {
    try (var context = new AnnotationConfigApplicationContext()) {
      context.registerBean(TaskEventStream.class, () -> stream);
      context.refresh();

      context.publishEvent(new JobRunChanged("intake"));

      verify(broadcaster).execute(any());
    }
  }

  @Test
  void keepsOnlyOnePendingBroadcastForBurstOfChanges() {
    try (var context = new AnnotationConfigApplicationContext()) {
      context.registerBean(TaskEventStream.class, () -> stream);
      context.refresh();

      context.publishEvent(new StateWritten(Map.of(), Map.of()));
      context.publishEvent(new StateWritten(Map.of(), Map.of()));
      context.publishEvent(new StateWritten(Map.of(), Map.of()));

      verify(broadcaster).execute(queued.capture());
      queued.getValue().run();
      context.publishEvent(new StateWritten(Map.of(), Map.of()));
      verify(broadcaster, times(2)).execute(any());
    }
  }

  @Test
  void handsEachBrowserItsOwnStream() {
    assertThat(stream.open()).isNotSameAs(stream.open());
  }

  @Test
  void endsConnectionWhoseWriteFailedInsteadOfMerelyForgettingIt() {
    AtomicBoolean ended = new AtomicBoolean();
    SseEmitter gone =
        new SseEmitter(0L) {
          @Override
          public void send(SseEventBuilder builder) throws IOException {
            throw new IOException("socket gone");
          }

          @Override
          public void complete() {
            ended.set(true);
          }
        };

    stream.send(gone, "changed", "changed");

    assertThat(ended).isTrue();
  }

  @Test
  void tellsEveryOpenBrowserThatTheStateChanged() {
    try (var context = new AnnotationConfigApplicationContext()) {
      context.registerBean(TaskEventStream.class, () -> spiedStream);
      context.refresh();
      context.publishEvent(new StateWritten(Map.of(), Map.of()));
      verify(broadcaster).execute(queued.capture());
      SseEmitter browser = spiedStream.open();

      queued.getValue().run();

      verify(spiedStream).send(browser, "changed", "changed");
    }
  }

  @Test
  void queuesTheNextBroadcastWhenTheBackendRefusedTheLastOne() {
    doThrow(new RejectedExecutionException("stopping"))
        .doNothing()
        .when(broadcaster)
        .execute(any());
    try (var context = new AnnotationConfigApplicationContext()) {
      context.registerBean(TaskEventStream.class, () -> stream);
      context.refresh();

      context.publishEvent(new StateWritten(Map.of(), Map.of()));
      context.publishEvent(new StateWritten(Map.of(), Map.of()));

      verify(broadcaster, times(2)).execute(any());
    }
  }
}
