package dev.jagt.orchestrator.notify.route;

import static dev.jagt.orchestrator.notify.TestPlaceholdersBuilder.placeholders;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.notify.route.Routes.Routed;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MessagesTest {

  private static final ChannelAddress DESKTOP =
      new ChannelAddress("desktop", "desktop", "", List.of());

  private final Messages messages =
      new Messages(placeholders().build(new BoardUrl("8290", ""), mock(NextMove.class)));

  @Test
  void dropsTheTitleSegmentsLeftEmptyWhenThePointHasNoTask() {
    Notification install = Notification.install("install", "restart needed", "jar rebuilt");

    ChannelMessage message =
        messages.of(
            new Routed(
                DESKTOP, "jagt · {alias} · {task} · {title}", "{body}", Map.of(), Optional.empty()),
            install,
            Optional.empty());

    assertThat(message.title()).isEqualTo("jagt · restart needed");
  }

  @Test
  void keepsTheTaskSegmentsWhenThePointHasOneTask() {
    Notification stopped =
        Notification.watchdog("stopped", "ABC-42", "agent stopped", "silent").withAlias("p3");

    ChannelMessage message =
        messages.of(
            new Routed(
                DESKTOP, "jagt · {alias} · {task} · {title}", "{body}", Map.of(), Optional.empty()),
            stopped,
            Optional.empty());

    assertThat(message.title()).isEqualTo("jagt · p3 · ABC-42 · agent stopped");
  }

  @Test
  void carriesThePipelineLinkWhenTheReadListedOne() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt/ABC-42-api", TaskStatus.DEPLOYED)
            .build()
            .withChecks(c ->
                c.toBuilder()
                    .pipelineStatus("passed")
                    .pipelineUrl("https://host/pipelines/9")
                    .build());
    Notification sent = Notification.fromAgent("deployed", "ABC-42", "deployed", "");

    ChannelMessage message =
        messages.of(
            new Routed(DESKTOP, "", "{pipeline}", Map.of(), Optional.empty()),
            sent,
            Optional.of(task));

    assertThat(message.text()).isEqualTo("https://host/pipelines/9");
  }

  @Test
  void namesNoRoleWhenNoRoleOfTheTaskOwnsThePoint() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt/ABC-42-api", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.roles(Map.of("reviewer", RoleRecord.defaults())))
            .build();
    Notification sent = Notification.watchdog("acceptance-passed", "ABC-42", "t", "b");

    ChannelMessage message =
        messages.of(
            new Routed(DESKTOP, "", "[{role}]", Map.of(), Optional.empty()),
            sent,
            Optional.of(task));

    assertThat(message.text()).isEqualTo("[]");
  }

  @Test
  void leavesTaskPlaceholdersEmptyWhenTheTaskHasNoMessageOrHistory() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt/ABC-42-api", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.history(List.of()))
            .build();
    Notification sent = Notification.watchdog("stopped", "ABC-42", "t", "b");

    ChannelMessage message =
        messages.of(
            new Routed(DESKTOP, "", "[{said}][{origin}][{stop}]", Map.of(), Optional.empty()),
            sent,
            Optional.of(task));

    assertThat(message.text()).isEqualTo("[][][]");
  }

  @Test
  void leavesAnUnknownPlaceholderAsWritten() {
    Notification install = Notification.install("install", "restart needed", "jar rebuilt");

    ChannelMessage message =
        messages.of(
            new Routed(DESKTOP, "", "{nope} {body}", Map.of(), Optional.empty()),
            install,
            Optional.empty());

    assertThat(message.text()).isEqualTo("{nope} jar rebuilt");
  }

  @Test
  void namesTheTopicWhenTheNotificationHasNoTitle() {
    Notification install = Notification.install("install", " ", "jar rebuilt");

    ChannelMessage message =
        messages.of(
            new Routed(DESKTOP, "jagt · {title}", "", Map.of(), Optional.empty()),
            install,
            Optional.empty());

    assertThat(message.title()).isEqualTo("jagt · install");
  }

  @Test
  void carriesThePointTheTaskAndTheAliasToTheChannel() {
    Notification stopped =
        Notification.watchdog("stopped", "ABC-42", "agent stopped", "silent").withAlias("p3");

    ChannelMessage message =
        messages.of(
            new Routed(DESKTOP, "t", "x", Map.of(), Optional.empty()), stopped, Optional.empty());

    assertThat(message)
        .isEqualTo(new ChannelMessage("stopped", "ABC-42", "p3", "t", "x", Attempt.untracked()));
  }
}
