package dev.jagt.orchestrator.notify.point;

import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.notify.point.PointCatalogue.Standing;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.service.stop.PhaseProfiles;
import dev.jagt.orchestrator.task.TaskState;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** The points a task stands at now, each as the routes name it. */
@Component
public class PointStands {

  private final InstalledRoles roles;
  private final PhaseProfiles profiles;
  private final ConfigService config;

  public PointStands(InstalledRoles roles, PhaseProfiles profiles, ConfigService config) {
    this.roles = roles;
    this.profiles = profiles;
    this.config = config;
  }

  public List<Standing> of(TaskState task) {
    StopHold hold = StopHold.of(task, profiles.at(task));
    Set<String> routed = config.load().notifications().routeDefs().keySet();
    return PointCatalogue.of(task, roles.points(), hold).stream()
        .map(found -> PointCatalogue.byReason(task, found, routed))
        .toList();
  }

  public boolean stands(TaskState task, String pointId, String key) {
    return of(task).stream()
        .anyMatch(found -> found.point().id().equals(pointId) && found.key().equals(key));
  }
}
