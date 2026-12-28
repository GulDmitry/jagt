package dev.jagt.orchestrator.service.reach;

import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.review.ReachOffers;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.GitRemote;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * The lost reach a task's step waits on: a needed one standing for a code host the task's
 * repositories live on. It ends on the first read through that seam that succeeds; nothing here
 * decides a status.
 */
@Component
@RequiredArgsConstructor
public class ReachHold implements ReachOffers.Waits {

  private static final Set<Step> HOST_STEPS =
      EnumSet.of(
          Step.SHIP,
          Step.DEPLOY,
          Step.ROUND_CHECKS,
          Step.ROUND_THREADS,
          Step.ROUND_CHECKS_DONE,
          Step.THREADS_DONE);

  private final Reach reach;

  public Optional<ReachLost> holding(TaskState task) {
    return reach.standing().stream().filter(lost -> holds(lost, task)).findFirst();
  }

  /** As {@link #holding(TaskState)}, for a step that goes through the code host. */
  public Optional<ReachLost> holding(TaskState task, Step step) {
    return HOST_STEPS.contains(step) ? holding(task) : Optional.empty();
  }

  /** Whether {@code lost} is a needed reach standing for a code host {@code task} lives on. */
  public boolean holds(ReachLost lost, TaskState task) {
    return lost.scope().need() == ReachNeed.NEEDED
        && task.repos().stream().anyMatch(repo -> on(lost, repo));
  }

  /**
   * The project of a task repository {@code lost} stands for: the one to probe the host through.
   */
  public Optional<String> projectOf(ReachLost lost, Collection<TaskState> tasks) {
    return tasks.stream()
        .flatMap(task -> task.repos().stream())
        .filter(repo -> repo.project() != null && on(lost, repo))
        .map(TaskRepo::project)
        .findFirst();
  }

  @Override
  public @Nullable String waitingOn(TaskState task) {
    return holding(task).map(this::says).orElse(null);
  }

  public String says(ReachLost lost) {
    return lost.driver() + " at " + lost.host() + ": " + lost.said();
  }

  private static boolean on(ReachLost lost, TaskRepo repo) {
    String project = lost.scope().project();
    return project.isBlank()
        ? GitRemote.onHostOf(repo.remoteUrl(), "https://" + lost.host())
        : project.equals(repo.project());
  }
}
