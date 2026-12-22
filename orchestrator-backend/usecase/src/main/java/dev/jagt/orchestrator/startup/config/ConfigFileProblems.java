package dev.jagt.orchestrator.startup.config;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigRanges;
import dev.jagt.orchestrator.service.VisualizeConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** What a loaded config file says wrong of itself, read from its values alone. */
public final class ConfigFileProblems {

  private ConfigFileProblems() {}

  public static List<Problem> companions(Map<String, ProjectConfig> projects) {
    return projects.entrySet().stream().flatMap(entry -> companionsOf(entry, projects)).toList();
  }

  private static Stream<Problem> companionsOf(
      Map.Entry<String, ProjectConfig> entry, Map<String, ProjectConfig> projects) {
    return entry.getValue().companions().stream()
        .filter(companion -> !projects.containsKey(companion))
        .map(companion -> {
          String key = "orchestrator.projects." + entry.getKey() + ".companions";
          return new Problem(
              key,
              key
                  + " names '"
                  + companion
                  + "', which is not a project. Add it under projects, or remove it.");
        });
  }

  public static List<Problem> diagramCheck(ConfigFile config) {
    VisualizeConfig visualize = config.agent().visualizeOrDefault();
    if (visualize.diagramCheckNamed()) {
      return List.of();
    }
    String key = "orchestrator.agent.visualize.diagramCheck";
    return List.of(
        new Problem(
            key,
            key
                + " is '"
                + visualize.diagramCheck()
                + "': it is "
                + VisualizeConfig.MERMAID
                + " or "
                + VisualizeConfig.NONE
                + "."));
  }

  /**
   * A number is read as written or not at all: one outside its range is refused, never replaced.
   */
  public static List<Problem> numbers(ConfigFile config) {
    return ConfigRanges.refusals(config).stream()
        .map(refusal -> {
          String key = "orchestrator." + refusal.key();
          return new Problem(
              key, key + " is " + refusal.value() + ": it must be " + refusal.range() + ".");
        })
        .toList();
  }
}
