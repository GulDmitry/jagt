package dev.jagt.orchestrator.surface.board;

import static dev.jagt.orchestrator.surface.board.TestBoardApiBuilder.boardApi;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.testing.FakeClock;
import jakarta.servlet.AsyncEvent;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.ThrowingConsumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockAsyncContext;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class TaskEventStreamHeartbeatTest {

  private final TaskScheduler scheduler = mock(TaskScheduler.class);
  private final ScheduledExecutorService broadcaster = mock(ScheduledExecutorService.class);
  private final ArgumentCaptor<Runnable> heartbeat = ArgumentCaptor.captor();
  private final TaskEventStream stream =
      new TaskEventStream(new FakeClock(), scheduler, broadcaster);
  private final TaskEventStream spiedStream = spy(stream);
  private final TaskEventStream beatingStream =
      spy(new TaskEventStream(new FakeClock(), scheduler, mock(ScheduledExecutorService.class)));

  @Test
  void namesTheRunAndBeatsOnceToBrowserThatOpens() {

    SseEmitter browser = spiedStream.open();

    verify(spiedStream).send(eq(browser), eq("open"), anyString());
    verify(spiedStream).send(browser, "beat", "20000");
  }

  @Test
  void beatsEveryOpenBrowserWhenTheHeartbeatFires() {
    SseEmitter browser = beatingStream.open();
    verify(scheduler)
        .scheduleAtFixedRate(heartbeat.capture(), any(Instant.class), any(Duration.class));

    heartbeat.getValue().run();

    verify(beatingStream, times(2)).send(browser, "beat", "20000");
  }

  static Stream<Arguments> connectionEndings() {
    return Stream.of(
        Arguments.of("completed", (ThrowingConsumer<MockAsyncContext>) MockAsyncContext::complete),
        Arguments.of(
            "timed out",
            (ThrowingConsumer<MockAsyncContext>)
                connection ->
                    connection.getListeners().getFirst().onTimeout(new AsyncEvent(connection))),
        Arguments.of(
            "failed",
            (ThrowingConsumer<MockAsyncContext>)
                connection ->
                    connection
                        .getListeners()
                        .getFirst()
                        .onError(new AsyncEvent(connection, new IOException("reset")))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("connectionEndings")
  void beatsNoBrowserWhoseConnectionEnded(String ending, ThrowingConsumer<MockAsyncContext> ends)
      throws Throwable {
    MvcResult opened =
        MockMvcBuilders.standaloneSetup(
                boardApi(mock(TaskViews.class)).withStream(beatingStream).build())
            .build()
            .perform(MockMvcRequestBuilders.get("/api/events").accept("text/event-stream"))
            .andReturn();
    MockAsyncContext connection =
        (MockAsyncContext) Objects.requireNonNull(opened.getRequest().getAsyncContext());

    ends.accept(connection);
    verify(scheduler)
        .scheduleAtFixedRate(heartbeat.capture(), any(Instant.class), any(Duration.class));
    heartbeat.getValue().run();

    verify(beatingStream, times(1)).send(any(), eq("beat"), eq("20000"));
  }

  @Test
  void beatsEveryOpenBoardOnTheConfiguredInterval() {
    TaskEventStream stream =
        new TaskEventStream(new FakeClock(), scheduler, mock(ScheduledExecutorService.class));

    stream.open();

    verify(scheduler)
        .scheduleAtFixedRate(
            any(Runnable.class),
            eq(Instant.parse("2026-10-23T10:00:20Z")),
            eq(Duration.ofSeconds(20)));
  }
}
