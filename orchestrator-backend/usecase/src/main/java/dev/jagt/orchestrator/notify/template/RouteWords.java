package dev.jagt.orchestrator.notify.template;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * What a route's title, text, {@code when:} and {@code expires} say, read against the catalogue.
 */
final class RouteWords {

  private RouteWords() {}

  static List<Problem> problems(
      Placeholders placeholders, String key, Optional<Point> point, RouteDef route) {
    List<Problem> problems = new ArrayList<>();
    problems.addAll(templateProblems(placeholders, key, point, route.title()));
    problems.addAll(templateProblems(placeholders, key, point, route.text()));
    problems.addAll(conditionProblems(placeholders, key, route));
    return problems;
  }

  private static List<Problem> conditionProblems(
      Placeholders placeholders, String key, RouteDef route) {
    List<Problem> problems = new ArrayList<>();
    route.whenEntries().keySet().stream()
        .filter(name -> !placeholders.names().contains(name))
        .sorted()
        .forEach(name ->
            problems.add(
                new Problem(
                    key + ".when",
                    key
                        + ".when names the placeholder '"
                        + name
                        + "'; the placeholders are "
                        + placeholders.names())));
    if (route.expires() != null && route.expiresWindow().isEmpty()) {
      problems.add(
          new Problem(
              key + ".expires",
              key + ".expires is '" + route.expires() + "', which is no duration such as 30m"));
    }
    return problems;
  }

  private static List<Problem> templateProblems(
      Placeholders placeholders, String key, Optional<Point> point, @Nullable String template) {
    if (template == null) {
      return List.of();
    }
    List<Problem> problems = new ArrayList<>();
    for (String unknown : MessageTemplate.unknownIn(template, placeholders.names())) {
      problems.add(
          new Problem(
              key,
              key
                  + " uses the placeholder {"
                  + unknown
                  + "}; the placeholders are "
                  + placeholders.names()));
    }
    if (point.filter(Point::raised).isPresent()) {
      for (String ofTask : MessageTemplate.ofTaskIn(template, placeholders.taskNames())) {
        problems.add(
            new Problem(
                key,
                key + " uses {" + ofTask + "}, but " + point.get().id() + " stands from no task"));
      }
    }
    return problems;
  }
}
