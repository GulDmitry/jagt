package dev.jagt.orchestrator.notify.template;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.task.stop.StopReason;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public class RouteProblems {

  private static final String NOTIFICATIONS = "orchestrator.notifications.";
  private static final String CHANNELS = NOTIFICATIONS + "channels.";
  private static final String POINTS = NOTIFICATIONS + "points.";

  private final InstalledRoles roles;

  public RouteProblems(InstalledRoles roles) {
    this.roles = roles;
  }

  public List<Problem> of(NotificationsConfig notifications) {
    List<Problem> problems = new ArrayList<>();
    notifications
        .routeDefs()
        .forEach((id, routes) ->
            routes.forEach(route -> problems.addAll(routeProblems(notifications, id, route))));
    notifications.stopDefs().keySet().stream()
        .filter(key -> StopReason.ofId(key).isEmpty())
        .sorted()
        .forEach(key -> problems.add(unknownReason(key)));
    return problems;
  }

  private static Problem unknownReason(String key) {
    String path = NOTIFICATIONS + "stops." + key;
    List<String> reasons = Arrays.stream(StopReason.values()).map(StopReason::id).toList();
    return new Problem(path, path + " names no stop reason; the reasons are " + reasons);
  }

  public Problem droppedNote(
      Map<String, List<RouteDef>> routes, Set<String> silent, String name, String variable) {
    String key = CHANNELS + name + ".webhookEnv";
    List<String> toldNowhere =
        routes.entrySet().stream()
            .filter(point -> point.getValue().stream().anyMatch(r -> name.equals(r.channel())))
            .filter(point -> point.getValue().stream().allMatch(r -> silent.contains(r.channel())))
            .map(Map.Entry::getKey)
            .sorted()
            .toList();
    String text =
        key
            + " names the environment variable '"
            + variable
            + "', which is not set, so "
            + name
            + " tells nothing";
    return new Problem(key, toldNowhere.isEmpty() ? text : text + "; told nowhere: " + toldNowhere);
  }

  public List<Problem> inert(Set<String> routed, Predicate<String> roleEnabled) {
    List<Problem> notes = new ArrayList<>();
    routed.forEach(
        id -> disabledRoleOf(id, roleEnabled).ifPresent(role -> notes.add(inertNote(id, role))));
    return notes;
  }

  private List<Problem> routeProblems(
      NotificationsConfig notifications, String id, RouteDef route) {
    String key = POINTS + id;
    List<Problem> problems = new ArrayList<>();
    Optional<Point> point = pointOf(id);
    if (point.isEmpty()) {
      problems.add(new Problem(key, key + " names no point; the points are " + pointIds()));
    }
    if (route.channel() == null || !notifications.channelDefs().containsKey(route.channel())) {
      problems.add(
          new Problem(
              key,
              key
                  + " routes to the channel '"
                  + route.channel()
                  + "', which orchestrator.notifications.channels does not declare; it declares "
                  + notifications.channelDefs().keySet()));
    }
    if (route.text() == null || route.text().isBlank()) {
      problems.add(new Problem(key, key + " routes to '" + route.channel() + "' with no text"));
    }
    problems.addAll(templateProblems(key, point, route.title()));
    problems.addAll(templateProblems(key, point, route.text()));
    return problems;
  }

  private static List<Problem> templateProblems(
      String key, Optional<Point> point, @Nullable String template) {
    if (template == null) {
      return List.of();
    }
    List<Problem> problems = new ArrayList<>();
    for (String unknown : MessageTemplate.unknownIn(template)) {
      problems.add(
          new Problem(
              key,
              key
                  + " uses the placeholder {"
                  + unknown
                  + "}; the placeholders are "
                  + MessageTemplate.PLACEHOLDERS));
    }
    if (point.filter(Point::raised).isPresent()) {
      for (String ofTask : MessageTemplate.ofTaskIn(template)) {
        problems.add(
            new Problem(
                key,
                key + " uses {" + ofTask + "}, but " + point.get().id() + " stands from no task"));
      }
    }
    return problems;
  }

  private Optional<Point> pointOf(String id) {
    return roles.points().stream().filter(point -> point.id().equals(id)).findFirst();
  }

  private List<String> pointIds() {
    return roles.points().stream().map(Point::id).toList();
  }

  private Optional<String> disabledRoleOf(String pointId, Predicate<String> roleEnabled) {
    boolean builtIn = Points.builtIn().stream().anyMatch(point -> point.id().equals(pointId));
    if (builtIn || pointOf(pointId).isEmpty()) {
      return Optional.empty();
    }
    return roles.definitions().stream()
        .map(RoleDefinition::id)
        .filter(role -> pointId.startsWith(role + "-"))
        .filter(roleEnabled.negate())
        .findFirst();
  }

  private static Problem inertNote(String pointId, String role) {
    return new Problem(
        POINTS + pointId, POINTS + pointId + " is never told: the role " + role + " is disabled");
  }
}
