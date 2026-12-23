package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.report.TestCheckersBuilder.checkers;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReachOffers;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.HumanWait;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.event.KeyValuePair;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class HumanWaitRecorderTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final AnnotationConfigApplicationContext context =
      new AnnotationConfigApplicationContext();
  private final TaskState holding =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
          .standing(sb -> sb.report(AgentReport.QUESTION))
          .work(wb -> wb.waits(List.of(new HumanWait(1_000, 0, HumanWait.Why.QUESTION))))
          .build();
  private final TaskState left =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
          .work(wb -> wb.waits(List.of(new HumanWait(1_000, 0, HumanWait.Why.QUESTION))))
          .build();
  private StateService state;
  private Clock clock = Clock.fixed(Instant.ofEpochMilli(9_000), ZoneOffset.UTC);

  @BeforeEach
  void registersTheRecorderOverTheTempState() {
    state = stateService().withRoot(root).build(context::publishEvent);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults().withArbiter(ConfigFile.ArbiterConfig.defaults().withMode("off")));
    context.registerBean(
        HumanWaitRecorder.class,
        () ->
            new HumanWaitRecorder(
                state,
                new Rounds(
                    config,
                    _ -> false,
                    new ReachOffers(() -> false, () -> false, _ -> null),
                    _ -> null,
                    checkers().build()),
                clock,
                checkers().build()));
  }

  @Test
  void recordsTheIntervalQuestionHoldsTheHumanAndLogsItOnceTheSessionIsAnswered() {
    try (FakeLogCapture log = new FakeLogCapture(HumanWaitRecorder.class)) {
      clock = Clock.fixed(Instant.ofEpochMilli(5_000), ZoneOffset.UTC);
      context.refresh();
      state.putTask("ABC-77", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

      state.updateTask(
          "ABC-77", task -> task.withStanding(s -> s.withReport(AgentReport.QUESTION)));
      state.updateTask("ABC-77", task -> task.withStanding(s -> s.withReport(AgentReport.PLAIN)));

      assertThat(state.task("ABC-77").orElseThrow().work().waits())
          .containsExactly(new HumanWait(5_000, 5_000, HumanWait.Why.QUESTION));
      assertThat(log.events())
          .filteredOn(event ->
              "human wait closed".equals(event.getMessage())
                  && event.getKeyValuePairs().contains(new KeyValuePair("task", "ABC-77")))
          .singleElement()
          .extracting(ILoggingEvent::getKeyValuePairs)
          .asInstanceOf(InstanceOfAssertFactories.LIST)
          .contains(
              new KeyValuePair("task", "ABC-77"),
              new KeyValuePair("why", HumanWait.Why.QUESTION),
              new KeyValuePair("millis", 0L));
    }
  }

  @Test
  void keepsAnIntervalOpenAcrossRestartWhileTheHumanStillHoldsTheTurn() {
    stateService().withRoot(root).build().putTask("ABC-42", holding);
    state = stateService().withRoot(root).build(context::publishEvent);
    context.refresh();

    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());

    assertThat(state.task("ABC-42").orElseThrow().work().waits())
        .containsExactly(new HumanWait(1_000, 0, HumanWait.Why.QUESTION));
  }

  @Test
  void closesAnIntervalAfterRestartOnceTheTurnHasLeftTheHuman() {
    stateService().withRoot(root).build().putTask("ABC-42", left);
    state = stateService().withRoot(root).build(context::publishEvent);
    context.refresh();

    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());

    var waits = state.task("ABC-42").orElseThrow().work().waits();

    assertThat(waits).containsExactly(new HumanWait(1_000, 9_000, HumanWait.Why.QUESTION));
  }

  @Test
  void opensNoWaitOnApprovedRequestWhileItsChecksRun() {
    context.refresh();

    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("running").build()));

    assertThat(state.task("ABC-42").orElseThrow().work().waits()).isEmpty();
  }
}
