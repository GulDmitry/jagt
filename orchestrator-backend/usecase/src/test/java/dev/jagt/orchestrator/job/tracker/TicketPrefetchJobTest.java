package dev.jagt.orchestrator.job.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.KeptTicketTexts;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.usage.UsageLedger;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class TicketPrefetchJobTest {

  @TempDir private static Path root;

  private final StateService state = mock(StateService.class);
  private final ConfigService config = mock(ConfigService.class);
  private final Assistants assistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
  private final OrchestratorPaths paths =
      new OrchestratorPaths(
          OrchestratorProperties.defaults()
              .withRoot(root.toString())
              .withStateFile(root.resolve("state.json").toString()),
          FakeHost.machine());
  private final TicketTexts tickets =
      new TicketTexts(
          assistants,
          new UsageTracker(
              state, new UsageLedger(new JsonMapper(), paths.recordPaths(), new FakeClock())),
          new KeptTicketTexts(paths));
  private final TicketPrefetchJob job = new TicketPrefetchJob(config, tickets);

  @Test
  void holdsWorkingTasksTicketForItsNextReview() {
    Map<String, TaskState> tasks =
        Map.of(
            "ABC-42",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-42"))
                .build());
    when(state.tasks()).thenReturn(tasks);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("act", null, null, null, null)));
    when(assistants.tracker().readTicketText("https://tracker.example/ABC-42"))
        .thenReturn(new Answer<>(Optional.of("Summary: accept v3 calls"), TokenUsage.NONE));

    job.runOn(tasks);

    assertThat(tickets.of("ABC-42")).contains("Summary: accept v3 calls");
  }

  @Test
  void asksOncePerStintEvenWhereTheReadFailed() {
    Map<String, TaskState> tasks =
        Map.of(
            "ABC-43",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-43"))
                .build());
    when(state.tasks()).thenReturn(tasks);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("act", null, null, null, null)));
    when(assistants.tracker().readTicketText("https://tracker.example/ABC-43"))
        .thenReturn(Answer.unavailable());

    job.runOn(tasks);
    job.runOn(tasks);

    verify(assistants.tracker(), times(1)).readTicketText("https://tracker.example/ABC-43");
  }

  @Test
  void readsNothingWhereNoMasterWillReview() {
    Map<String, TaskState> tasks =
        Map.of(
            "ABC-44",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-44"))
                .build());
    when(state.tasks()).thenReturn(tasks);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("off", null, null, null, null)));

    job.runOn(tasks);

    verify(assistants.tracker(), never()).readTicketText("https://tracker.example/ABC-44");
  }

  @Test
  void readsNoTicketAgainAfterRestartOrSecondEntry() {
    TaskState working =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-45"))
            .build();
    Map<String, TaskState> tasks = Map.of("ABC-45", working);
    when(state.tasks()).thenReturn(tasks);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("act", null, null, null, null)));
    when(assistants.tracker().readTicketText("https://tracker.example/ABC-45"))
        .thenReturn(new Answer<>(Optional.of("Summary: accept v3 calls"), TokenUsage.NONE));
    job.runOn(tasks);
    Assistants restartAssistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
    TicketTexts restartedTickets =
        new TicketTexts(
            restartAssistants,
            new UsageTracker(
                state, new UsageLedger(new JsonMapper(), paths.recordPaths(), new FakeClock())),
            new KeptTicketTexts(paths));

    new TicketPrefetchJob(config, restartedTickets).runOn(tasks);

    verify(restartAssistants.tracker(), never()).readTicketText("https://tracker.example/ABC-45");
    assertThat(restartedTickets.of("ABC-45")).contains("Summary: accept v3 calls");
  }
}
