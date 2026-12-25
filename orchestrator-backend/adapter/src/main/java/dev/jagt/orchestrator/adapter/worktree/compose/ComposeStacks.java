package dev.jagt.orchestrator.adapter.worktree.compose;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.OneLine;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;

/** Takes a worktree's compose stacks down or stops them, and logs what each command answered. */
@Slf4j
final class ComposeStacks {

  private static final Duration LIST_TIMEOUT = Duration.ofSeconds(30);
  private static final Duration DOWN_TIMEOUT = Duration.ofMinutes(3);

  private final Processes processRunner;

  ComposeStacks(Processes processRunner) {
    this.processRunner = processRunner;
  }

  void remove(Path worktree) {
    stopWith(worktree, Stop.REMOVE);
  }

  void suspend(Path worktree) {
    stopWith(worktree, Stop.SUSPEND);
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
    Set<String> projects = new LinkedHashSet<>(List.of(ComposeProjects.name(worktree)));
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

  private record Stop(List<String> words, String effect) {
    static final Stop REMOVE =
        new Stop(List.of("down", "-v", "--remove-orphans"), "removed anyway");
    static final Stop SUSPEND = new Stop(List.of("stop"), "stacks left running");
  }
}
