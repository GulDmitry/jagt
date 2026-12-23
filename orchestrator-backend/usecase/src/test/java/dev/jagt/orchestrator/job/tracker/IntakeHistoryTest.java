package dev.jagt.orchestrator.job.tracker;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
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
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.ticket.TicketScreen;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IntakeHistoryTest {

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
  void holdsTheKeysOfTheTasksItRunsAndOfTheOnesItAlreadyFinished() {
    when(stateService.tasks())
        .thenReturn(Map.of("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build()));
    when(finished.all())
        .thenReturn(
            List.of(
                FinishedTask.of(
                    "ABC-2",
                    TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                        .ticket(tb -> tb.alias("a2"))
                        .build(),
                    0L)));

    assertThat(history.held()).containsExactlyInAnyOrder("ABC-1", "ABC-2");
  }

  @Test
  void triesAgainOnTheNextPollAnItemItTurnedAway() {
    when(stateService.tasks()).thenReturn(Map.of());
    when(finished.all()).thenReturn(List.of());

    history.turnAway("ABC-42", "nothing routes it");

    assertThat(history.held()).isEmpty();
  }

  @Test
  void tellsHumanAboutAnItemItTurnedAwayOnceRatherThanEveryPoll() {
    history.turnAway("ABC-42", "nothing routes it");
    history.turnAway("ABC-42", "nothing routes it");

    verify(notifications, times(1)).send(any(Notification.class));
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
  void tellsARefusedItemOnceAcrossPollsAndAcrossARestart() {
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

  @Test
  void tellsPauseOnceWhileItStandsAndAgainAfterItEnded() {
    history.pauseOn(3, 3);
    history.pauseOn(4, 3);
    history.pauseOff();
    history.pauseOn(3, 3);

    verify(notifications, times(2))
        .send(argThat(sent -> "intake waits on your reviews".equals(sent.title())));
  }

  @Test
  void keepsNoPauseBesideTheTurnedAwayKeys() throws Exception {
    history.pauseOn(3, 3);
    history.turnAway("ABC-42", "nothing routes it");

    assertThat(Files.readAllLines(paths.markerPaths().intakeTurnedAway()))
        .containsExactly("ABC-42");
  }

  @Test
  void tellsHumanHowToStartTurnedAwayItemByHand() {
    history.turnAway("ABC-42", "nothing routes it");

    verify(notifications)
        .send(
            argThat(sent ->
                "intake cannot start ABC-42".equals(sent.title())
                    && "nothing routes it — start it with the board's `do ABC-42 <project>`"
                        .equals(sent.body())));
  }

  @Test
  void doesNotTellAgainAfterRestartAboutAnItemItTurnedAway() {
    history.turnAway("ABC-42", "nothing routes it");

    IntakeHistory restarted =
        new IntakeHistory(stateService, finished, notifications, paths.markerPaths());
    restarted.turnAway("ABC-42", "nothing routes it");

    verify(notifications, times(1)).send(any(Notification.class));
  }

  @Test
  void tellsAgainAboutKeyOlderThanTheWindowItReadsAfterRestart() throws Exception {
    Files.writeString(
        paths.markerPaths().intakeTurnedAway(), "OLD-1\n" + "ABC-42\n".repeat(20_000));
    history.turnAway("ABC-42", "nothing routes it");
    history.turnAway("OLD-1", "nothing routes it");

    verify(notifications, times(1))
        .send(argThat(sent -> "intake cannot start OLD-1".equals(sent.title())));
    verify(notifications, times(1)).send(any(Notification.class));
  }

  @Test
  void keepsTheKeysOfEarlierTurnsBesideNewOne() throws Exception {
    history.turnAway("ABC-42", "nothing routes it");
    history.turnAway("ABC-43", "nothing routes it");

    assertThat(Files.readAllLines(paths.markerPaths().intakeTurnedAway()))
        .containsExactly("ABC-42", "ABC-43");
  }
}
