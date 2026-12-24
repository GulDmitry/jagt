package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.notify.PointCatalogue.Standing;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.service.stop.PhaseProfiles;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Tells each point a persisted task stands at once per key. What stands when the first read comes,
 * a restart included, is recorded without telling.
 */
@Component
public class PointWatch {

  private final StateService state;
  private final NotificationSink notifications;
  private final InstalledRoles roles;
  private final PhaseProfiles profiles;
  private final ConfigService config;
  private final AtomicBoolean primed = new AtomicBoolean();

  public PointWatch(
      StateService state,
      NotificationSink notifications,
      InstalledRoles roles,
      PhaseProfiles profiles,
      ConfigService config) {
    this.state = state;
    this.notifications = notifications;
    this.roles = roles;
    this.profiles = profiles;
    this.config = config;
  }

  @EventListener
  void observe(StateWritten written) {
    scan(written.tasks());
  }

  public void sweep() {
    scan(state.tasks());
  }

  private synchronized void scan(Map<String, TaskState> tasks) {
    boolean silent = !primed.getAndSet(true);
    Set<String> routed = config.load().notifications().routeDefs().keySet();
    tasks.forEach((taskId, task) -> tellOnce(taskId, task, silent, routed));
  }

  private void tellOnce(String taskId, TaskState task, boolean silent, Set<String> routed) {
    StopHold hold = StopHold.of(task, profiles.at(task));
    for (Standing found : PointCatalogue.of(task, roles.points(), hold)) {
      Standing standing = PointCatalogue.byReason(task, found, routed);
      String id = standing.point().id();
      if (task.round().toldOrNone().saidPoint(id, standing.key())) {
        continue;
      }
      tell(taskId, standing, silent);
    }
  }

  private void tell(String taskId, Standing standing, boolean silent) {
    Point point = standing.point();
    String id = point.id();
    String key = standing.key();
    AtomicBoolean fresh = new AtomicBoolean();
    state.reduce(
        taskId,
        (reducer, current) -> {
          if (current.round().toldOrNone().saidPoint(id, key)) {
            return current;
          }
          fresh.set(true);
          return reducer.gates().told(current, point, key);
        });
    if (fresh.get() && !silent) {
      notifications.send(Notification.fromAgent(id, taskId, id.replace('-', ' '), key));
    }
  }
}
