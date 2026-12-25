package dev.jagt.orchestrator.job.refine.source;

import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.FinishedTask;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The Master's verdicts a person undid: work it passed and was reverted, work it failed and was
 * deployed.
 */
@Component
@RequiredArgsConstructor
class UndoneVerdictsSource implements RefineSource {

  private final FinishedTasks finished;

  @Override
  public String id() {
    return "master-disagreements";
  }

  @Override
  public List<RefineItem> since(long cursor) {
    return finished.all().stream()
        .filter(task -> task.finishedAt() > cursor)
        .flatMap(task -> subject(task).map(said -> item(task, said)).stream())
        .sorted(Comparator.comparingLong(RefineItem::at))
        .toList();
  }

  private RefineItem item(FinishedTask task, String subject) {
    return new RefineItem(id(), task.finishedAt(), task.identity().id(), subject, "");
  }

  private static Optional<String> subject(FinishedTask task) {
    return said(task).map(verdict -> verdict + version(task));
  }

  private static Optional<String> said(FinishedTask task) {
    if (task.passedThenReverted()) {
      return Optional.of("passed then reverted");
    }
    return task.failedThenDeployed() ? Optional.of("failed then deployed") : Optional.empty();
  }

  private static String version(FinishedTask task) {
    String digest = task.stamp().brief("master");
    return digest.isEmpty() ? "" : " (master brief " + digest + ")";
  }
}
