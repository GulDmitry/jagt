package dev.jagt.orchestrator.adapter.worktree;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.service.OneLine;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnProperty(
    prefix = "orchestrator",
    name = "containers",
    havingValue = "docker-compose",
    matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class DockerComposeContainers implements WorktreeContainers {

  private static final Duration LIST_TIMEOUT = Duration.ofSeconds(30);
  private static final Duration DOWN_TIMEOUT = Duration.ofMinutes(3);

  private final Processes processRunner;

  @Override
  public Map<String, String> environment(Path worktree) {
    return Map.of("COMPOSE_PROJECT_NAME", projectName(worktree));
  }

  @Override
  public Optional<Path> installCommands(Path worktree) {
    try {
      return Optional.of(ComposeShims.install(worktree));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("compose shims not written")
          .addKeyValue("path", worktree)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "stacks named after the session's first worktree")
          .log();
      return Optional.empty();
    }
  }

  @Override
  public void writeStackName(Path worktree) {
    try {
      ComposeShims.writeStackName(worktree, projectName(worktree));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("compose stack name not written")
          .addKeyValue("path", worktree)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "stacks named after the session's first worktree")
          .log();
    }
  }

  /**
   * {@code <repository>-<task>} of {@code .../<task>/worktrees/<repository>}, as compose allows.
   */
  static String projectName(Path worktree) {
    Path folder = worktree.toAbsolutePath().normalize();
    Path parent = folder.getParent();
    Path owner =
        parent != null && "worktrees".equals(String.valueOf(parent.getFileName()))
            ? parent.getParent()
            : parent;
    String task = owner == null ? "" : String.valueOf(owner.getFileName());
    return (folder.getFileName() + "-" + task)
        .toLowerCase(Locale.ROOT)
        .replaceAll("[^a-z0-9_-]+", "-")
        .replaceAll("^[^a-z0-9]+", "");
  }

  @Override
  public void stop(Path worktree) {
    stopWith(worktree, Stop.REMOVE);
  }

  @Override
  public void suspend(Path worktree) {
    stopWith(worktree, Stop.SUSPEND);
  }

  @Override
  public Optional<String> startCommand() {
    return Optional.of("docker compose up -d --wait");
  }

  @Override
  public boolean starts(List<String> words) {
    return composes(words, "up");
  }

  @Override
  public boolean enters(List<String> words) {
    return composes(words, "exec");
  }

  @Override
  public boolean runtimeDown(String output) {
    return output.toLowerCase(Locale.ROOT).contains("cannot connect to the docker daemon");
  }

  private static boolean composes(List<String> words, String subcommand) {
    int compose = Math.max(words.indexOf("compose"), words.indexOf("docker-compose"));
    return compose >= 0 && words.subList(compose + 1, words.size()).contains(subcommand);
  }

  private void stopWith(Path worktree, Stop how) {
    try {
      stopOrThrow(worktree, how);
    } catch (Processes.CommandFailed | JacksonException e) {
      log.atWarn()
          .setMessage("worktree containers stop failed")
          .addKeyValue("path", worktree)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", how.effect())
          .log();
    }
  }

  private void stopOrThrow(Path worktree, Stop how) {
    String docker = Executables.resolve("docker");
    Processes.Result listed;
    try {
      listed =
          processRunner.run(
              null, LIST_TIMEOUT, List.of(docker, "compose", "ls", "--all", "--format", "json"));
    } catch (Processes.CommandFailed e) {
      if (e.getCause() instanceof IOException) {
        return;
      }
      throw e;
    }
    Set<String> projects = new LinkedHashSet<>(List.of(projectName(worktree)));
    if (listed.exitCode() == 0) {
      projects.addAll(ComposeProjects.under(listed.stdout(), ComposeProjects.roots(worktree)));
    }
    for (String project : projects) {
      List<String> command =
          Stream.concat(Stream.of(docker, "compose", "-p", project), how.words().stream()).toList();
      report(worktree, project, how, processRunner.run(null, DOWN_TIMEOUT, command));
    }
  }

  private static void report(Path worktree, String project, Stop how, Processes.Result down) {
    if (down.exitCode() == 0) {
      log.atInfo()
          .setMessage("worktree containers stopped")
          .addKeyValue("path", worktree)
          .addKeyValue("project", project)
          .addKeyValue("exit", 0)
          .log();
      return;
    }
    log.atWarn()
        .setMessage("worktree containers stop failed")
        .addKeyValue("path", worktree)
        .addKeyValue("project", project)
        .addKeyValue("exit", down.exitCode())
        .addKeyValue("cause", OneLine.clipped(down.stderr()))
        .addKeyValue("effect", how.effect())
        .log();
  }

  static final class ComposeProjects {

    private static final JsonMapper MAPPER = new JsonMapper();

    private ComposeProjects() {}

    /** A directory already gone is matched by its plain absolute path. */
    static List<Path> roots(Path worktree) {
      Path absolute = worktree.toAbsolutePath().normalize();
      try {
        return List.of(worktree.toRealPath(), absolute);
      } catch (IOException _) {
        return List.of(absolute);
      }
    }

    /** A project belongs to the worktree when its first compose file does. */
    static List<String> under(String composeLsJson, List<Path> roots) {
      List<String> projects = new ArrayList<>();
      for (JsonNode project : MAPPER.readTree(composeLsJson)) {
        String first = project.path("ConfigFiles").asString("").split(",", 2)[0].trim();
        if (first.isEmpty()) {
          continue;
        }
        Path file = Path.of(first).toAbsolutePath().normalize();
        if (roots.stream().anyMatch(file::startsWith)) {
          projects.add(project.path("Name").asString(""));
        }
      }
      return projects;
    }
  }

  private record Stop(List<String> words, String effect) {
    static final Stop REMOVE =
        new Stop(List.of("down", "-v", "--remove-orphans"), "removed anyway");
    static final Stop SUSPEND = new Stop(List.of("stop"), "stacks left running");
  }
}
