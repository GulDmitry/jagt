package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.plan.BuildToolCrash;
import dev.jagt.orchestrator.service.plan.PlanProbing;
import dev.jagt.orchestrator.service.verify.RequiredChecks;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.Remote;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The project's own command, run by jagt rather than by the agent that says it passed. An agent's
 * "done and verified" is a claim; this is the measurement, taken before a hand-back is allowed to
 * reach a human.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class Verification {

  private final ConfigService configService;
  private final Processes processes;
  private final PlanProbing probing;
  private final WorktreeChanges changes;
  private final WorktreeDiffs diffs;

  /**
   * What a run is over: the worktree's tree state and the probes declared. EMPTY where git could
   * not read the tree.
   */
  public Optional<String> key(TaskState task) {
    String probes =
        task.gate().probes().stream().map(Probe::toString).collect(Collectors.joining("\n"));
    return changes.state(task).map(tree -> Turn.digestOf(tree + "\n" + probes));
  }

  /**
   * Each failure the commands reported, one per failing repository: empty means every one of them
   * passed, or none is configured. {@code beforeEach} runs before each command.
   */
  public List<String> failures(TaskState task, Runnable beforeEach) {
    return task.repos().stream()
        .map(repo -> {
          beforeEach.run();
          return failureOf(repo);
        })
        .flatMap(Optional::stream)
        .toList();
  }

  /**
   * The files {@code output} fails in when none of them is among the task's changes: the base is
   * red there, not the tree. EMPTY where the output names no file, a changed one is among them, or
   * git could not list the changes.
   */
  public List<String> failingOutsideTheDiff(TaskState task, String output) {
    List<String> roots = task.repos().stream().map(TaskRepo::worktreePath).toList();
    Set<String> failing = FailingLocations.in(output, roots);
    Optional<Set<String>> touched =
        diffs
            .paths(task)
            .map(byProject ->
                byProject.values().stream().flatMap(List::stream).collect(Collectors.toSet()));
    boolean untouched =
        touched.filter(paths -> failing.stream().noneMatch(paths::contains)).isPresent();
    return untouched ? List.copyOf(failing) : List.of();
  }

  /**
   * Each probe the ratified plan declared, with its result, run in the repository it names; the
   * task's id is its branch. {@code beforeEach} runs before each probe.
   */
  public List<Probe> probed(String taskId, TaskState task, Runnable beforeEach) {
    return task.gate().probes().stream()
        .map(probe -> {
          beforeEach.run();
          return probedIn(taskId, task, probe);
        })
        .toList();
  }

  private Probe probedIn(String taskId, TaskState task, Probe probe) {
    String project = probe.repo() == null ? task.project() : probe.repo();
    String worktree =
        task.repos().stream()
            .filter(repo -> Objects.equals(repo.project(), project))
            .findFirst()
            .map(TaskRepo::worktreePath)
            .orElse(task.placement().worktreePath());
    return probing.probed(taskId, Path.of(worktree), remoteOf(project), List.of(probe)).getFirst();
  }

  private Remote remoteOf(@Nullable String project) {
    ProjectConfig config = project == null ? null : configService.load().projects().get(project);
    return config == null ? Remote.ORIGIN : config.gitRemote();
  }

  private Optional<String> failureOf(TaskRepo repo) {
    ProjectConfig project = configService.load().projects().get(repo.project());
    if (project == null) {
      return Optional.empty();
    }
    List<String> command = command(project);
    if (command.isEmpty()) {
      return missed(repo, project.requiredChecks(), "has no verifyCommand to run it");
    }
    Processes.Result result = run(repo, project, command);
    if (result.exitCode() == 0) {
      return missed(
          repo,
          RequiredChecks.withoutOutput(
              project.requiredChecks(), result.stdout() + "\n" + result.stderr()),
          "left no output in `" + String.join(" ", command) + "`");
    }
    log.atInfo()
        .setMessage("verification failed")
        .addKeyValue("project", repo.project())
        .addKeyValue("command", String.join(" ", command))
        .addKeyValue("exit", result.exitCode())
        .log();
    return Optional.of(
        "["
            + repo.project()
            + "] `"
            + String.join(" ", command)
            + "` exited "
            + result.exitCode()
            + "\n"
            + BuildOutput.tail(result));
  }

  private Optional<String> missed(TaskRepo repo, List<String> checks, String reason) {
    if (checks.isEmpty()) {
      return Optional.empty();
    }
    log.atInfo()
        .setMessage("required check missed")
        .addKeyValue("project", repo.project())
        .addKeyValue("value", String.join(",", checks))
        .log();
    return Optional.of(
        "[" + repo.project() + "] required check " + RequiredChecks.named(checks) + " " + reason);
  }

  private Processes.Result run(TaskRepo repo, ProjectConfig project, List<String> command) {
    Path worktree = Path.of(repo.worktreePath());
    Processes.Result result = processes.run(worktree, project.verifyTimeoutOrDefault(), command);
    if (result.exitCode() == 0 || !BuildToolCrash.in(BuildOutput.tail(result))) {
      return result;
    }
    log.atInfo()
        .setMessage("verification run again")
        .addKeyValue("project", repo.project())
        .addKeyValue("cause", BuildToolCrash.error(BuildOutput.tail(result)).orElse(""))
        .log();
    return processes.run(worktree, project.verifyTimeoutOrDefault(), command);
  }

  /**
   * A project the configuration no longer names runs nothing, rather than failing the report that
   * asks.
   */
  static List<String> command(@Nullable ProjectConfig project) {
    return project == null || project.verifyCommand() == null ? List.of() : project.verifyCommand();
  }

  /** Whether the project owes a verification run: it names a command or a required check. */
  static boolean owed(@Nullable ProjectConfig project) {
    return !command(project).isEmpty() || (project != null && !project.requiredChecks().isEmpty());
  }
}
