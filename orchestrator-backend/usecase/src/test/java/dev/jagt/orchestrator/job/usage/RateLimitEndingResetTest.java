package dev.jagt.orchestrator.job.usage;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RateLimitEndingResetTest {

  private static final Instant FAILED_AT = Instant.parse("2026-10-23T08:00:00Z");

  @TempDir private Path root;

  private final FakeClock clock = new FakeClock();
  private final AgentWords words =
      new AgentWords() {
        @Override
        public String rateLimitError() {
          return "rate_limit";
        }
      };
  private final UsageLimits limits =
      new UsageLimits(
          Optional.of(() ->
              new SubscriptionUsage.Read(
                  new SubscriptionUsage.Snapshot(
                      List.of(new SubscriptionUsage.Window("5h", 10, Optional.empty())),
                      Optional.empty()))));
  private TaskStops stops;
  private RateLimitEnding ending;

  @BeforeEach
  void setUp() {
    StateService state = stateService().withRoot(root).build();
    stops = taskStops().withRoot(root).build(state, clock);
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withHalt(
                            new Session.Halt(
                                Session.Halt.Kind.FAILED, FAILED_AT.toEpochMilli(), "rate_limit"))))
            .build());
    stops.stop("ABC-42", TaskStop.Trigger.SILENT, "its turn failed: rate_limit");
    ending =
        new RateLimitEnding(
            limits, words, taskStops().withRoot(root).endings(state, clock), state, clock);
  }

  @ParameterizedTest
  @CsvSource({"-60,true", "0,true", "60,false"})
  void stopStandsUnlessLimitReadCameAfterTheFailureShowingNoWindowAtItsLimit(
      long readOffsetSeconds, boolean stands) {
    limits.refresh(FAILED_AT.plusSeconds(readOffsetSeconds));

    ending.endIfReset("ABC-42");

    assertThat(stops.stopped("ABC-42")).isEqualTo(stands);
  }

  @Test
  void stopStandsWhereNoLimitReadWasMadeYet() {
    ending.endIfReset("ABC-42");

    assertThat(stops.stopped("ABC-42")).isTrue();
  }

  @Test
  void stopEndedOnTheResetIsLoggedAtInfoNamingTheTask() {
    limits.refresh(FAILED_AT.plusSeconds(60));

    try (FakeLogCapture log = new FakeLogCapture(RateLimitEnding.class)) {
      ending.endIfReset("ABC-42");

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel().toString()).isEqualTo("INFO");
            assertThat(event.getFormattedMessage()).isEqualTo("stop ended on usage reset");
          });
    }
  }
}
