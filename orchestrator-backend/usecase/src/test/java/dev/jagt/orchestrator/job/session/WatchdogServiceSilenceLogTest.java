package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.TestWatchdogTaskBuilder.watchedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.time.Clock;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.event.KeyValuePair;

class WatchdogServiceSilenceLogTest {

  @TempDir private Path root;

  private WatchdogWorldModel world;

  @BeforeEach
  void givenWindowReadAsUnread() {
    world = new WatchdogWorldModel(root);
    world.readsAsUnread();
  }

  @Test
  void logsWhatEndedTheSessionAsTheCauseNeverNull() {
    world.getState().putTask("ABC-1", watchedTask().withStatus(TaskStatus.NEW).build());
    world.signed("ABC-1", new SessionSign.Ended("Error: Invalid MCP configuration"), 5_000);

    assertThat(world.stoppedLogFieldsOf("ABC-1"))
        .singleElement()
        .asInstanceOf(InstanceOfAssertFactories.LIST)
        .contains(new KeyValuePair("cause", "Error: Invalid MCP configuration"));
  }

  @Test
  void logsSilentAsTheCauseOfSessionThatWentQuietWithoutWord() {
    world.getState().putTask("ABC-1", watchedTask().withStatus(TaskStatus.NEW).build());

    assertThat(world.stoppedLogFieldsOf("ABC-1"))
        .singleElement()
        .asInstanceOf(InstanceOfAssertFactories.LIST)
        .contains(new KeyValuePair("cause", "silent"));
  }

  @Nested
  class OfAnInProgressTaskWhoseSessionEnded {

    private final FakeLogCapture log = new FakeLogCapture(SilenceAlert.class);

    @BeforeEach
    void givenEndedSession() {
      world.getState().putTask("ABC-1", watchedTask().build());
      world.signed("ABC-1", new SessionSign.Ended(null), 5_000);
    }

    @AfterEach
    void detachTheLog() {
      log.close();
    }

    @Test
    void logsOnceWhileTheSameSilenceKeepsStandingWithinTheStaleWindow() {
      world.getWatchdog().run();
      world.getWatchdog().run();

      assertThat(log.events())
          .filteredOn(event -> "task stopped".equals(event.getMessage()))
          .hasSize(1);
    }

    @Test
    void logsOnceForOneSilenceAcrossRestart() {
      world.getWatchdog().run();
      WatchdogService restarted = world.watchdogAt(new FakeClock());

      restarted.run();

      assertThat(log.events())
          .filteredOn(event -> "task stopped".equals(event.getMessage()))
          .hasSize(1);
    }

    @Test
    void logsOnceForOneSilenceAcrossManyStaleWindows() {
      Clock clock = mock(Clock.class);
      when(clock.millis()).thenReturn(10_000_000L, 10_300_000L, 10_600_000L, 12_000_000L);
      WatchdogService staling = world.watchdogAt(clock);

      staling.run();
      staling.run();
      staling.run();
      staling.run();

      assertThat(log.events())
          .filteredOn(event -> "task stopped".equals(event.getMessage()))
          .hasSize(1);
    }
  }
}
