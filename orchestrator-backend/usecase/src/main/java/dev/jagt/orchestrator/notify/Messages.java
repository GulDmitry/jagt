package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.notify.Routes.Routed;
import dev.jagt.orchestrator.notify.template.MessageTemplate;
import dev.jagt.orchestrator.notify.template.TaskFields;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.StopDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.StopReason;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Fills a route's title and text. A placeholder about the task is empty for a point without one,
 * and a title drops the segments left empty.
 */
@Component
public class Messages {

  public static final List<String> PLACEHOLDERS = MessageTemplate.PLACEHOLDERS;
  public static final List<String> OF_ANY_POINT = MessageTemplate.OF_ANY_POINT;

  private static final String SEPARATOR = " · ";

  private final BoardUrl board;
  private final NextMove next;

  private final ConfigService config;

  public Messages(BoardUrl board, NextMove next, ConfigService config) {
    this.board = board;
    this.next = next;
    this.config = config;
  }

  public ChannelMessage of(Routed routed, Notification sent, Optional<TaskState> task) {
    Map<String, Supplier<String>> values = values(sent, task);
    return new ChannelMessage(
        sent.point(),
        sent.taskId(),
        sent.alias(),
        withoutEmptySegments(MessageTemplate.fill(routed.title(), values)),
        MessageTemplate.fill(routed.text(), values));
  }

  private static String withoutEmptySegments(String title) {
    return String.join(
        SEPARATOR,
        Arrays.stream(title.split(SEPARATOR)).filter(segment -> !segment.isBlank()).toList());
  }

  private Map<String, Supplier<String>> values(Notification sent, Optional<TaskState> task) {
    Map<String, Supplier<String>> entries =
        new java.util.HashMap<>(TaskFields.of(task, sent.point(), this::nextOf));
    entries.put("who", () -> task.map(this::whoEnds).orElse(""));
    entries.put("task", () -> orEmpty(sent.taskId()));
    entries.put("alias", () -> orEmpty(sent.alias()));
    entries.put("title", () -> titleOf(sent));
    entries.put("body", sent::body);
    entries.put("board", () -> sent.taskId() == null ? board.root() : board.ofTask(sent.taskId()));
    return entries;
  }

  private static String titleOf(Notification sent) {
    return sent.title().isBlank() ? sent.topic().name().toLowerCase(Locale.ROOT) : sent.title();
  }

  private String whoEnds(TaskState task) {
    TaskStop stop = task.work().stop();
    if (stop == null) {
      return "";
    }
    Map<String, StopDef> defs = config.load().notifications().stopDefs();
    return StopReason.of(stop.trigger())
        .map(reason -> defs.get(reason.id()))
        .map(StopDef::role)
        .orElse("");
  }

  private String nextOf(TaskState task) {
    Move move = next.of(task);
    return move.ask() == null ? move.hint() : move.ask();
  }

  private static String orEmpty(@Nullable String text) {
    return text == null ? "" : text;
  }
}
