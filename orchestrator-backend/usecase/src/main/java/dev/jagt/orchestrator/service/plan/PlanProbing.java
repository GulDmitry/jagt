package dev.jagt.orchestrator.service.plan;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.gate.ToolGate;
import dev.jagt.orchestrator.service.git.WorktreeHooks;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.Remote;
import dev.jagt.orchestrator.task.text.ListTail;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Runs a task's probes in its worktree, under the guard and the git hooks its session's own lines
 * get.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PlanProbing {

  private static final Duration LIMIT = Duration.ofMinutes(5);
  private static final int LINES = 20;
  private static final int CHARACTERS = 2_000;

  private final Processes processes;
  private final ToolGate toolGate;
  private final WorktreeContainers containers;

  @Value("${server.port}")
  private final int boardPort;

  public List<Probe> probed(String taskBranch, Path worktree, Remote remote, List<Probe> probes) {
    return probes.stream().map(probe -> probe(taskBranch, worktree, remote, probe)).toList();
  }

  private Probe probe(String taskBranch, Path worktree, Remote remote, Probe probe) {
    return switch (probe.kind()) {
      case COMMAND ->
          toolGate
              .refusal(String.join(" ", probe.words()), taskBranch, boardPort, remote)
              .map(refused -> probe.probed(false, refused))
              .orElseGet(() -> run(worktree, probe, probe.words()));
      case REF ->
          run(
              worktree,
              probe,
              List.of("git", "rev-parse", "--verify", "--quiet", probe.words().getFirst()));
      case ARTIFACT -> artifact(worktree, probe);
    };
  }

  private Probe run(Path worktree, Probe probe, List<String> command) {
    Map<String, String> env = new HashMap<>(WorktreeHooks.gitEnvironment(worktree));
    env.putAll(containers.environment(worktree));
    Probe first = attempt(worktree, probe, command, env);
    if (!first.failed() || first.excerpt() == null || !BuildToolCrash.in(first.excerpt())) {
      return first;
    }
    log.atInfo()
        .setMessage("probe run again")
        .addKeyValue("cmd", probe.toString())
        .addKeyValue("cause", Causes.named(BuildToolCrash.error(first.excerpt()).orElse("")))
        .log();
    return attempt(worktree, probe, command, env);
  }

  private Probe attempt(Path worktree, Probe probe, List<String> command, Map<String, String> env) {
    try {
      Processes.Result result = processes.run(worktree, LIMIT, env, command);
      boolean passed = result.exitCode() == probe.exit();
      if (!passed) {
        log.atInfo()
            .setMessage("probe failed")
            .addKeyValue("cmd", probe.toString())
            .addKeyValue("exit", result.exitCode())
            .log();
      }
      return probe.probed(
          passed, "exit " + result.exitCode() + excerpt(result.stdout() + "\n" + result.stderr()));
    } catch (IllegalStateException failed) {
      log.atInfo()
          .setMessage("probe failed")
          .addKeyValue("cmd", probe.toString())
          .addKeyValue("cause", Causes.of(failed))
          .log();
      return probe.probed(false, excerpt(withCause(failed)).strip());
    }
  }

  private static String withCause(IllegalStateException failed) {
    return failed.getCause() == null
        ? String.valueOf(failed.getMessage())
        : failed.getMessage() + ": " + Causes.of(failed.getCause());
  }

  /** A link out of the worktree is no file in it. */
  private static Probe artifact(Path worktree, Probe probe) {
    try {
      boolean inside =
          worktree.resolve(probe.words().getFirst()).toRealPath().startsWith(worktree.toRealPath());
      return probe.probed(inside, inside ? "" : "it resolves outside the worktree");
    } catch (NoSuchFileException _) {
      return probe.probed(false, "no such file");
    } catch (IOException unreadable) {
      return probe.probed(false, "jagt could not read it: " + unreadable);
    }
  }

  private static String excerpt(String output) {
    List<String> lines = output.strip().lines().toList();
    String tail = String.join("\n", ListTail.last(lines, LINES));
    String capped = tail.length() <= CHARACTERS ? tail : tail.substring(tail.length() - CHARACTERS);
    return Optional.of(capped).filter(text -> !text.isBlank()).map(text -> "\n" + text).orElse("");
  }
}
