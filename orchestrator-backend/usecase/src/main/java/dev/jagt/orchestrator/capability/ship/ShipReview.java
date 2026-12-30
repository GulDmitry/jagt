package dev.jagt.orchestrator.capability.ship;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.ReportTemplates;
import dev.jagt.orchestrator.service.RequiredChecks;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.service.report.RoundVerdict;
import dev.jagt.orchestrator.service.worktree.change.TargetBranch;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.RepoChange;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** What a ship finds in a task's repositories: the ones carrying work, or why nothing is sent. */
@Service
@RequiredArgsConstructor
public class ShipReview {

  private final ConfigService configService;
  private final WorktreeChanges changes;
  private final RoundVerdict roundVerdict;
  private final ShipModes shipModes;

  /** What the request's description is written from; empty where the project has no template. */
  String description(TaskState task, ConfigFile config) {
    String verdict = roundVerdict.of(task).orElse(ShipDescription.NO_VERDICT);
    return ShipDescription.of(ReportTemplates.of(config, task.placement().projects()), verdict);
  }

  public Review of(String taskId, TaskState task, ConfigFile config) {
    List<ShipTarget> targets = targets(task, config);
    Map<ShipTarget, RepoChange> read = readChanges(targets);
    Optional<Outcome> unreadable = unreadableRefusal(taskId, read);
    if (unreadable.isPresent()) {
      return new Review(unreadable.get(), targets, List.of());
    }
    List<ShipTarget> carrying = targets.stream().filter(target -> carries(target, read)).toList();
    return new Review(carryingRefusal(taskId, task, carrying).orElse(null), targets, carrying);
  }

  private Optional<Outcome> carryingRefusal(
      String taskId, TaskState task, List<ShipTarget> carrying) {
    if (carrying.isEmpty()) {
      return Optional.of(
          Outcome.nothing(
              "ship " + taskId + ": nothing to ship — no repository of this task holds work"));
    }
    return requiredChecksRefusal(taskId, task, carrying)
        .or(() -> unrecordedBaseRefusal(taskId, task, carrying));
  }

  private Optional<Outcome> requiredChecksRefusal(
      String taskId, TaskState task, List<ShipTarget> carrying) {
    List<String> unverified = task.checks().unverified();
    return carrying.stream()
        .map(target ->
            Map.entry(
                target.project(),
                RequiredChecks.notRun(
                    configService.project(target.project()).requiredChecks(), unverified)))
        .filter(unrun -> !unrun.getValue().isEmpty())
        .findFirst()
        .map(unrun ->
            Outcome.nothing(
                "ship "
                    + taskId
                    + ": required check "
                    + RequiredChecks.named(unrun.getValue())
                    + " of "
                    + unrun.getKey()
                    + " is unverified; nothing is relayed"));
  }

  private Optional<Outcome> unrecordedBaseRefusal(
      String taskId, TaskState task, List<ShipTarget> carrying) {
    return carrying.stream()
        .map(target -> unrecordedBase(taskId, task, target))
        .flatMap(Optional::stream)
        .findFirst()
        .map(unrecorded ->
            Outcome.nothing(
                "ship "
                    + taskId
                    + ": HEAD holds commits of "
                    + unrecorded
                    + " that the target lacks, and no base was recorded for it; rebase"
                    + " onto it and call retarget_task with it, or drop those commits"));
  }

  /**
   * One already in review stays in whatever it holds: a later commit and the drafted replies both
   * go there.
   */
  private static boolean carries(ShipTarget target, Map<ShipTarget, RepoChange> changes) {
    if (target.hasRequest()) {
      return true;
    }
    return switch (changes.get(target)) {
      case RepoChange.Read read -> read.holdsWork();
      case RepoChange.Unreadable unreadable -> true;
      case null -> throw new IllegalStateException("no snapshot of " + target.project());
    };
  }

  private static Optional<Outcome> unreadableRefusal(
      String taskId, Map<ShipTarget, RepoChange> changes) {
    return changes.values().stream()
        .filter(RepoChange.Unreadable.class::isInstance)
        .map(RepoChange.Unreadable.class::cast)
        .findFirst()
        .map(unreadable ->
            Outcome.nothing(
                "ship "
                    + taskId
                    + ": git cannot read "
                    + unreadable.project().value()
                    + " ("
                    + unreadable.cause()
                    + "); nothing is relayed until it answers"));
  }

  private Map<ShipTarget, RepoChange> readChanges(List<ShipTarget> targets) {
    Map<ShipTarget, RepoChange> read = new LinkedHashMap<>();
    for (ShipTarget target : targets) {
      if (!target.hasRequest()) {
        read.put(
            target,
            changes.snapshot(target.project(), target.worktreePath(), target.targetBranch()));
      }
    }
    return read;
  }

  private Optional<String> unrecordedBase(String taskId, TaskState task, ShipTarget target) {
    return changes.unrecordedBase(
        target.project(),
        target.worktreePath(),
        target.targetBranch(),
        taskId,
        changes.ownTips(target.project(), target.worktreePath(), task));
  }

  private List<ShipTarget> targets(TaskState task, ConfigFile config) {
    return task.repos().stream()
        .map(repo ->
            new ShipTarget(
                Objects.requireNonNull(repo.project()),
                Objects.requireNonNull(repo.worktreePath()),
                TargetBranch.of(
                    task, configService.project(Objects.requireNonNull(repo.project()))),
                repo.hasReviewRequest() && !repo.finished(),
                !config.hasNoCodeHost(repo.project()),
                !configService.project(repo.project()).gitRemote().local(),
                shipModes.jagtShips(repo.project())))
        .toList();
  }

  /**
   * {@code refusal} is set when nothing may be relayed; {@code carrying} then is not to be read.
   */
  public record Review(
      @Nullable Outcome refusal, List<ShipTarget> targets, List<ShipTarget> carrying) {}
}
