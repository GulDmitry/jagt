package dev.jagt.orchestrator.startup;

import dev.jagt.orchestrator.config.ProjectProblems;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.config.source.keys.RenamedKeys;
import dev.jagt.orchestrator.config.source.keys.RetiredKeys;
import dev.jagt.orchestrator.config.source.keys.SpringReadKeys;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.ViewerConfig;
import dev.jagt.orchestrator.service.ConfigRanges;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A project is checked as far as the filesystem answers; asking a remote costs a fetch per project
 * per start.
 */
@Component
@RequiredArgsConstructor
public class ConfigCheck implements StartupCheck {

  private static final String CONFIG_FILE = "orchestrator.config-file";

  private final ConfigService configService;
  private final OrchestratorPaths paths;
  private final TaskWindows sessions;
  private final HostMachine host;
  private final SpringReadKeys springKeys;

  @Override
  public List<Problem> problems() {
    List<Problem> retired = retiredConfig();
    if (!retired.isEmpty()) {
      return retired;
    }
    List<Problem> shadowed = shadowingConfigDir();
    if (!shadowed.isEmpty()) {
      return shadowed;
    }
    ConfigFile config;
    try {
      config = configService.loadAsWritten();
    } catch (ConfigSource.Unreadable unreadable) {
      return List.of(new Problem(CONFIG_FILE, String.valueOf(unreadable.getMessage())));
    }
    List<Problem> problems = new ArrayList<>(retiredKeys());
    problems.addAll(viewerProblems(config));
    problems.addAll(numberProblems(config));
    Map<String, ProjectConfig> projects = config.projects();
    projects.forEach((key, project) -> problems.addAll(ProjectProblems.of(key, project)));
    problems.addAll(companionProblems(projects));
    return problems;
  }

  @Override
  public List<Problem> notes() {
    Set<String> bySpring = springKeys.names();
    List<Problem> notes = new ArrayList<>(renamedKeys());
    configService.unreadKeys().stream()
        .filter(key -> !bySpring.contains(key.substring("orchestrator.".length())))
        .map(key ->
            new Problem(
                key,
                key
                    + " is unknown: no setting reads it. Fix its name or remove it from "
                    + paths.configFile()
                    + "."))
        .forEach(notes::add);
    return notes;
  }

  private List<Problem> renamedKeys() {
    return configService.renamedKeysWritten().stream()
        .map(renamed ->
            new Problem(
                renamed.oldName(),
                renamed.oldName()
                    + " is now "
                    + renamed.newName()
                    + ". The old name is read until release "
                    + RenamedKeys.DROPPED_IN
                    + ": rename it in "
                    + paths.configFile()
                    + "."))
        .toList();
  }

  private static List<Problem> companionProblems(Map<String, ProjectConfig> projects) {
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

  /**
   * A file no longer read is worse than a missing one: everything it says is still true, and none
   * applies.
   */
  private List<Problem> retiredConfig() {
    Path retired = paths.root().resolve("config.json");
    if (!Files.exists(retired) || configService.fileExists()) {
      return List.of();
    }
    return List.of(
        new Problem(
            CONFIG_FILE,
            retired
                + " is no longer read — everything lives in "
                + paths.configFile()
                + " now, under one `orchestrator` root. Copy jagt.desktop.yml.dist next to it"
                + " and move your projects across:\n"
                + "    orchestrator:\n"
                + "      projects:\n"
                + "        my-project:\n"
                + "          path: /absolute/path/to/base/repository\n"
                + "          baseBranch: origin/main\n"
                + "          deployBranch: dev"));
  }

  /**
   * A key nothing binds is dropped in silence, so an older jagt.yml goes on saying what no longer
   * applies.
   */
  private List<Problem> retiredKeys() {
    return RetiredKeys.reasons().keySet().stream()
        .filter(this::declared)
        .sorted()
        .map(key ->
            new Problem(
                "orchestrator." + key,
                "orchestrator."
                    + key
                    + " is no longer read: "
                    + RetiredKeys.reasons().get(key)
                    + ". Remove it from "
                    + paths.configFile()
                    + "."))
        .toList();
  }

  private boolean declared(String dotted) {
    String[] path = dotted.split("\\.");
    String last = path[path.length - 1];
    return configService.declaredKeys(Arrays.copyOf(path, path.length - 1)).contains(last);
  }

  /**
   * Spring reads {@code ./config/application.yml} above anything a launch hands it, so it outranks
   * jagt.yml.
   */
  private List<Problem> shadowingConfigDir() {
    Path shadowing = host.workingDir().resolve("config").resolve("application.yml");
    if (!Files.exists(shadowing)) {
      return List.of();
    }
    return List.of(
        new Problem(
            "config/application.yml",
            shadowing
                + " outranks jagt.yml for every key it"
                + " names. Move what it holds into jagt.yml and delete it."));
  }

  /**
   * A number is read as written or not at all: one outside its range is refused, never replaced.
   */
  private static List<Problem> numberProblems(ConfigFile config) {
    return ConfigRanges.refusals(config).stream()
        .map(refusal -> {
          String key = "orchestrator." + refusal.key();
          return new Problem(
              key, key + " is " + refusal.value() + ": it must be " + refusal.range() + ".");
        })
        .toList();
  }

  private List<Problem> viewerProblems(ConfigFile config) {
    List<Problem> problems = new ArrayList<>();
    String session = config.viewer().session();
    if (session != null && !session.isBlank()) {
      sessions
          .unaddressable(session)
          .ifPresent(why ->
              problems.add(
                  new Problem(
                      "orchestrator.viewer.session",
                      "viewer.session '" + session + "' " + why + ". Pick another name.")));
    }
    String viewMode = config.viewer().viewMode();
    if (viewMode != null && !viewMode.isBlank() && !ViewerConfig.knowsViewMode(viewMode)) {
      problems.add(
          new Problem(
              "orchestrator.viewer.viewMode",
              "viewer.viewMode '" + viewMode + "' is not one of " + ViewerConfig.VIEW_MODES + "."));
    }
    return problems;
  }
}
