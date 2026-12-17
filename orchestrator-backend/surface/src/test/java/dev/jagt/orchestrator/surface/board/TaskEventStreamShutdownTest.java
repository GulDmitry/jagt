package dev.jagt.orchestrator.surface.board;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class TaskEventStreamShutdownTest {

  private final TaskScheduler scheduler = mock(TaskScheduler.class);
  private final ScheduledExecutorService broadcaster = mock(ScheduledExecutorService.class);
  private final ArgumentCaptor<Runnable> heartbeat = ArgumentCaptor.captor();
  private final TaskEventStream stream =
      new TaskEventStream(new FakeClock(), scheduler, broadcaster);
  private final TaskEventStream beatingStream =
      spy(new TaskEventStream(new FakeClock(), scheduler, mock(ScheduledExecutorService.class)));

  @Test
  void endsEveryBoardConnectionWhenTheBackendShutsDown() {
    SseEmitter browser = stream.open();

    stream.onApplicationEvent(new ContextClosedEvent(new StaticApplicationContext()));

    assertThatIllegalStateException().isThrownBy(() -> browser.send("late"));
  }

  @Test
  void handsBackAnAlreadyEndedStreamToTabThatReconnectsDuringShutdown() {
    stream.onApplicationEvent(new ContextClosedEvent(new StaticApplicationContext()));

    assertThatIllegalStateException().isThrownBy(() -> stream.open().send("reconnected"));
  }

  @Test
  void stopsTheHeartbeatWhenTheBackendShutsDown() {
    ScheduledFuture<?> beating = mock(ScheduledFuture.class);
    doReturn(beating)
        .when(scheduler)
        .scheduleAtFixedRate(any(Runnable.class), any(Instant.class), any(Duration.class));
    beatingStream.open();

    beatingStream.onApplicationEvent(new ContextClosedEvent(new StaticApplicationContext()));

    verify(beating).cancel(false);
  }

  @Test
  void stopsTheBroadcasterWithoutInterruptingWriteWhenTheBackendShutsDown() {

    stream.onApplicationEvent(new ContextClosedEvent(new StaticApplicationContext()));

    verify(broadcaster).shutdown();
    verify(broadcaster, never()).shutdownNow();
  }

  @Test
  void beatsNoBrowserItEndedAtShutdown() {
    final SseEmitter browser = beatingStream.open();
    verify(scheduler)
        .scheduleAtFixedRate(heartbeat.capture(), any(Instant.class), any(Duration.class));
    beatingStream.onApplicationEvent(new ContextClosedEvent(new StaticApplicationContext()));

    heartbeat.getValue().run();

    verify(beatingStream, times(1)).send(browser, "beat", "20000");
  }
}
