package dev.jagt.orchestrator.notify.route;

import dev.jagt.orchestrator.notify.route.Routes.Routed;
import dev.jagt.orchestrator.notify.template.MessageTemplate;
import dev.jagt.orchestrator.notify.template.Placeholders;
import dev.jagt.orchestrator.notify.template.sphere.PointSubject;
import dev.jagt.orchestrator.notify.template.sphere.Values;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Fills a route's title and text. A placeholder about the task is empty for a point without one,
 * and a title drops the segments left empty.
 */
@Component
public class Messages {

  private static final String SEPARATOR = " · ";

  private final Placeholders placeholders;

  public Messages(Placeholders placeholders) {
    this.placeholders = placeholders;
  }

  /** What a standing point is told as: its id for a title, its key for a body. */
  public Notification notificationOf(String taskId, TaskState task, String point, String key) {
    return Notification.fromAgent(point, taskId, point.replace('-', ' '), key)
        .withAlias(task.ticket().alias());
  }

  public Values valuesOf(Notification sent, Optional<TaskState> task) {
    return placeholders.of(new PointSubject(task, sent));
  }

  /** A message nothing records: one try, no key. */
  public ChannelMessage of(Routed routed, Notification sent, Optional<TaskState> task) {
    return of(routed, sent, valuesOf(sent, task), Attempt.untracked());
  }

  public ChannelMessage of(Routed routed, Notification sent, Values values, Attempt attempt) {
    return new ChannelMessage(
        sent.point(),
        sent.taskId(),
        sent.alias(),
        withoutEmptySegments(MessageTemplate.fill(routed.title(), values.forTemplate())),
        MessageTemplate.fill(routed.text(), values.forTemplate()),
        attempt);
  }

  private static String withoutEmptySegments(String title) {
    return String.join(
        SEPARATOR,
        Arrays.stream(title.split(SEPARATOR)).filter(segment -> !segment.isBlank()).toList());
  }
}
