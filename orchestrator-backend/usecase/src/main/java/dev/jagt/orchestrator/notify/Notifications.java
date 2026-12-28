package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.notify.channel.ChannelPosts;
import dev.jagt.orchestrator.notify.route.Messages;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.notify.route.Routes.Routed;
import dev.jagt.orchestrator.notify.template.RouteWhen;
import dev.jagt.orchestrator.port.TaskStore;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Tells a point nothing records, such as one of no task, to every channel routed for it whose
 * {@code when:} holds, each with its own text, retried in memory.
 */
@Component
public class Notifications implements NotificationSink {

  private final Routes routes;
  private final Messages messages;
  private final ChannelPosts posts;
  private final TaskStore tasks;

  public Notifications(Routes routes, Messages messages, ChannelPosts posts, TaskStore tasks) {
    this.routes = routes;
    this.messages = messages;
    this.posts = posts;
    this.tasks = tasks;
  }

  @Override
  public void send(Notification sent) {
    Optional<TaskState> task = sent.taskId() == null ? Optional.empty() : tasks.task(sent.taskId());
    Notification notification =
        task.map(taskState -> taskState.ticket().alias()).map(sent::withAlias).orElse(sent);
    for (Routed routed : routes.of(notification.point())) {
      if (holds(routed, notification, task)) {
        posts.post(routed.channel(), messages.of(routed, notification, task));
      }
    }
  }

  private boolean holds(Routed routed, Notification notification, Optional<TaskState> task) {
    return routed.when().isEmpty()
        || RouteWhen.holds(routed.when(), messages.valuesOf(notification, task));
  }
}
