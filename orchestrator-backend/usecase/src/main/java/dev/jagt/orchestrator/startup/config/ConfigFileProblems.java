package dev.jagt.orchestrator.startup.config;

import dev.jagt.orchestrator.config.session.VisualizeConfig;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigRanges;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

/** What a loaded config file says wrong of itself, read from its values alone. */
@Slf4j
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

  public static List<Problem> approvedDesigns(Map<String, ProjectConfig> projects) {
    return projects.entrySet().stream()
        .filter(entry -> !compiles(entry.getValue().approvedDesign()))
        .map(entry -> {
          String key = "orchestrator.projects." + entry.getKey() + ".approvedDesign";
          return new Problem(
              key,
              key
                  + " is '"
                  + entry.getValue().approvedDesign()
                  + "', which is not a regular expression. Fix it, or remove it.");
        })
        .toList();
  }

  private static boolean compiles(@Nullable String pattern) {
    try {
      Pattern.compile(pattern == null ? "" : pattern);
      return true;
    } catch (PatternSyntaxException e) {
      log.atInfo()
          .setMessage("approvedDesign is no regular expression")
          .addKeyValue("value", pattern)
          .addKeyValue("cause", e.getDescription())
          .addKeyValue("effect", "startup refuses it")
          .log();
      return false;
    }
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
