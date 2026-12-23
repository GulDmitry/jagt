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
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RateLimitEndingTest {

  private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");

  @TempDir private Path root;

  @ParameterizedTest
  @CsvSource({
    "rate_limit,SILENT,100,-60,false",
    "rate_limit,SILENT,100,60,true",
    "rate_limit,SILENT,100,,true",
    "rate_limit,SILENT,10,,false",
    "rate_limit,USAGE_LIMIT,100,-60,false",
    "rate_limit,USAGE_LIMIT,100,60,true",
    "overloaded,SILENT,100,-60,true",
    "rate_limit,PACE,100,-60,true"
  })
  void endsSilenceStopOnlyWhereTheLimitItFailedOnHasReset(
      String cause,
      TaskStop.Trigger trigger,
      double percentUsed,
      Long resetOffset,
      boolean stands) {
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    StateService state = stateService().withRoot(root).build();
    TaskStops stops = taskStops().withRoot(root).build(state, clock);
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withHalt(
                            new Session.Halt(
                                Session.Halt.Kind.FAILED,
                                NOW.minusSeconds(3_600).toEpochMilli(),
                                cause))))
            .build());
    stops.stop("ABC-42", trigger, "its turn failed: " + cause);
    Optional<Instant> reset = Optional.ofNullable(resetOffset).map(NOW::plusSeconds);
    UsageLimits limits =
        new UsageLimits(
            Optional.of(() ->
                new SubscriptionUsage.Read(
                    new SubscriptionUsage.Snapshot(
                        List.of(new SubscriptionUsage.Window("5h", percentUsed, reset)),
                        Optional.empty()))));
    limits.refresh(NOW);
    AgentWords words =
        new AgentWords() {
          @Override
          public String rateLimitError() {
            return "rate_limit";
          }
        };

    new RateLimitEnding(
            limits, words, taskStops().withRoot(root).endings(state, clock), state, clock)
        .endIfReset("ABC-42");

    assertThat(stops.stopped("ABC-42")).isEqualTo(stands);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "rate_limit|10800|USAGE_LIMIT|"
            + "its turn failed on the usage limit, which resets at 15:00 UTC",
        "rate_limit||USAGE_LIMIT|its turn failed on the usage limit, its reset unread",
        "overloaded|10800|SILENT|session silent"
      })
  void namesTheSilenceStopAfterTheLimitAndItsResetWhereTheTurnFailedOnIt(
      String cause, Long resetOffset, TaskStop.Trigger trigger, String evidence) {
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withHalt(
                            new Session.Halt(Session.Halt.Kind.FAILED, NOW.toEpochMilli(), cause))))
            .build());
    UsageLimits limits =
        new UsageLimits(
            Optional.of(() ->
                new SubscriptionUsage.Read(
                    new SubscriptionUsage.Snapshot(
                        List.of(
                            new SubscriptionUsage.Window(
                                "5h", 100, Optional.ofNullable(resetOffset).map(NOW::plusSeconds))),
                        Optional.empty()))));
    limits.refresh(NOW);
    AgentWords words =
        new AgentWords() {
          @Override
          public String rateLimitError() {
            return "rate_limit";
          }
        };

    TaskStop named =
        new RateLimitEnding(
                limits, words, taskStops().withRoot(root).endings(state, clock), state, clock)
            .named("ABC-42", new TaskStop(TaskStop.Trigger.SILENT, 5L, "session silent"));

    assertThat(named.trigger()).isEqualTo(trigger);
    assertThat(named.evidence()).isEqualTo(evidence);
  }
}
