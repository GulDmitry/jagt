package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.plan.PlanBaseline;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The code reviewer's read of a task's local change, judged against its approved plan. */
@Component
@RequiredArgsConstructor
public class PreShipPanel {

  private final CodeReviewPanel panel;
  private final PlanBaseline plan;
  private final ReviewLedger ledger;

  /** What the ledger of the task's own change says. */
  public RequestLedger held(String taskId) {
    return ledger.request(RequestLedger.treeKey(taskId));
  }

  /** Why git must not run for the task yet, parked on it; empty where it may. */
  public Optional<String> distrust(String taskId) {
    return panel.distrust(taskId);
  }

  /** Appends {@code entries} to the ledger of the task's own change. */
  public void record(String taskId, TaskState task, List<LedgerEntry> entries) {
    panel.record(
        new Subject(
            Objects.requireNonNull(task.project()),
            RequestLedger.treeKey(taskId),
            String.valueOf(task.placement().remoteUrl()),
            taskId),
        entries);
  }

  public Judgement review(
      String taskId, TaskState task, String tree, String diff, String model, Settings settings) {
    Subject subject =
        new Subject(
            Objects.requireNonNull(task.project()),
            "the local change of " + taskId + ", not yet shipped",
            String.valueOf(task.placement().remoteUrl()),
            taskId);
    RequestChange change =
        RequestChange.defaults()
            .withTitle(Objects.toString(task.ticket().title(), ""))
            .withDescription(plan.approved(taskId))
            .withBaseBranch(Objects.toString(task.ticket().baseBranch(), "its base branch"))
            .withHeadSha(tree)
            .withDiff(diff);
    Path checkout = Path.of(Objects.requireNonNull(task.placement().worktreePath()));
    return panel.review(subject, change, checkout, model, settings);
  }
}
