package dev.jagt.orchestrator.job.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.ticket.TicketScreen;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IntakeHistoryRefusalTest {

  private final StateService stateService = mock(StateService.class);
  private final FinishedTasks finished = mock(FinishedTasks.class);
  private final Notifications notifications = mock(Notifications.class);
  @TempDir private Path root;

  private OrchestratorPaths paths;
  private IntakeHistory history;

  @BeforeEach
  void historyOverStateOnDisk() {
    paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    history = new IntakeHistory(stateService, finished, notifications, paths.markerPaths());
  }

  @Test
  void tellsHumanTheTypedReasonAnItemWasRefusedWithoutAnyHandStartHint() {
    history.refuse("ABC-42", new TicketScreen.Refusal(TicketScreen.Kind.REFUSE_PATTERN, "iban"));

    verify(notifications)
        .send(
            argThat(sent ->
                "intake refused ABC-42".equals(sent.title())
                    && "the ticket's text matches the refuse pattern iban".equals(sent.body())));
  }

  @Test
  void tellsRefusedItemOnceAcrossPollsAndAcrossRestart() {
    TicketScreen.Refusal refusal =
        new TicketScreen.Refusal(TicketScreen.Kind.ATTACHMENT_TYPE, "xlsx");

    history.refuse("ABC-42", refusal);
    history.refuse("ABC-42", refusal);
    new IntakeHistory(stateService, finished, notifications, paths.markerPaths())
        .refuse("ABC-42", refusal);

    verify(notifications, times(1)).send(any(Notification.class));
  }

  @Test
  void triesAgainOnTheNextPollAnItemItRefused() {
    when(stateService.tasks()).thenReturn(Map.of());
    when(finished.all()).thenReturn(List.of());

    history.refuse("ABC-42", new TicketScreen.Refusal(TicketScreen.Kind.REFUSE_PATTERN, "iban"));

    assertThat(history.held()).isEmpty();
  }
}
