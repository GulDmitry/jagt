package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Standing;
import java.util.function.UnaryOperator;

/** The request links a task takes on: a first request, or a new review round. */
final class Linking {

  private Linking() {}

  static TaskState linked(TaskState task, TaskEffect.LinksRequests links, long now) {
    if (links.byProject().isEmpty()) {
      return links.newRound()
          ? task.withRequests(r -> r.withReviewRound(links.url(), now)).withStanding(active(now))
          : task.withRequests(r -> r.withMrUrl(links.url(), now));
    }
    return links.newRound()
        ? withRound(task, links, now)
        : task.withRequests(r -> r.withMrUrls(links.byProject(), now));
  }

  private static TaskState withRound(TaskState task, TaskEffect.LinksRequests links, long now) {
    TaskState linked = task.withRequests(r -> r.withReviewRound(links.byProject(), now));
    boolean landed =
        task.repos().stream()
            .anyMatch(
                repo -> repo.project() != null && links.byProject().containsKey(repo.project()));
    return landed ? linked.withStanding(active(now)) : linked;
  }

  private static UnaryOperator<Standing> active(long now) {
    return standing -> standing.toBuilder().lastActiveAt(now).build();
  }
}
