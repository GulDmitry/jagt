package dev.jagt.orchestrator.service.round;

import dev.jagt.orchestrator.port.ShipReadiness;
import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.PreShipRead;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * The pre-ship read's findings stay open until the session writes its blocks, and the change is
 * read before it ships, with or without a request, as {@link ShipReadiness} says. A read that
 * failed, or a reviewer that is off, holds nothing.
 */
@Service
@RequiredArgsConstructor
public class UnansweredFindings {

  private final StateService stateService;
  private final HandBackDue handBackDue;
  private final CodeReviewSettings settings;
  private final WorktreeDiffs changes;
  private final ShipReadiness readiness;

  /** Empty where none awaits an answer or a read; else the sentence a ship is declined with. */
  public Optional<String> awaiting(String taskId) {
    return stateService.task(taskId).flatMap(task -> answers(task).or(() -> unread(taskId, task)));
  }

  private Optional<String> answers(TaskState task) {
    return handBackDue
        .unanswered(task)
        .map(round ->
            round.threads()
                + " finding(s) of the latest review round await your block in "
                + Artifact.REPLIES.fileName()
                + " — answer each"
                + (task.round().untaken() == null
                    ? ""
                    : ", name round " + task.round().untaken().tag() + " in your report")
                + ", then ship");
  }

  private Optional<String> unread(String taskId, TaskState task) {
    if (!PreShipRead.due(task) || !settings.holdsTheUnreadShip()) {
      return Optional.empty();
    }
    return readiness.mayShip(taskId, changes.reviewKey(task))
        ? Optional.empty()
        : Optional.of(
            "the review before the ship has not read this change yet — it reads within a minute,"
                + " then ship");
  }
}
