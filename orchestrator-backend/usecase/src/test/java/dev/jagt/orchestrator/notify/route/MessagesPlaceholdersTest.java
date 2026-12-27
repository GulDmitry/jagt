package dev.jagt.orchestrator.notify.route;

import static dev.jagt.orchestrator.notify.TestPlaceholdersBuilder.placeholders;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.Phase;
import dev.jagt.orchestrator.notify.route.Routes.Routed;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MessagesPlaceholdersTest {

  private static final ChannelAddress DESKTOP =
      new ChannelAddress("desktop", "desktop", "", List.of());

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "{task}|ABC-42",
        "{alias}|p3",
        "{ticket}|https://tracker.example/ABC-42",
        "{title}|agent stopped",
        "{body}|silent for 6 min",
        "{status}|in_progress",
        "{said}|second line",
        "{next}|read the plan",
        "{project}|api",
        "{requests}|https://host.example/mr/1",
        "{request}|https://host.example/mr/1",
        "{pipeline}|passed",
        "{sha}|abc123",
        "{board}|http://localhost:8290/?task=ABC-42",
        "{role}|acceptance",
        "{stop}|rounds bring nothing new",
        "{origin}|master"
      })
  void fillsEveryPlaceholderFromTheTaskAndThePoint(String placeholder, String expected) {
    NextMove next = mock(NextMove.class);
    when(next.of(any()))
        .thenReturn(
            new Move(
                Phase.BUILD, Owner.YOU, Attention.REQUIRED, "read the plan", List.of(), null, "h"));
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(
                List.of(
                    TaskRepo.of("api", "/wt/ABC-42-api").withMrUrl("https://host.example/mr/1")))
            .standing(sb ->
                sb.message("first line\nsecond line\n \n")
                    .history(
                        List.of(
                            new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.BOARD),
                            new StatusChange(TaskStatus.IN_PROGRESS, 2L, ActionOrigin.MASTER))))
            .ticket(tb -> tb.alias("p3").ticketUrl("https://tracker.example/ABC-42"))
            .work(wb ->
                wb.roles(Map.of("acceptance", RoleRecord.defaults()))
                    .stop(new TaskStop(TaskStop.Trigger.STALLED, 1L, "evidence")))
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("passed").checksTip("abc123").build());
    Notification sent =
        Notification.watchdog("acceptance-passed", "ABC-42", "agent stopped", "silent for 6 min")
            .withAlias("p3");

    ChannelMessage message =
        new Messages(placeholders().build(new BoardUrl("8290", ""), next))
            .of(
                new Routed(DESKTOP, "", placeholder, Map.of(), Optional.empty()),
                sent,
                Optional.of(task));

    assertThat(message.text()).isEqualTo(expected);
  }
}
