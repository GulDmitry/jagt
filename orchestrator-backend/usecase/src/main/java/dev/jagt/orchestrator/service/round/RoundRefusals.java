package dev.jagt.orchestrator.service.round;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.round.RoundReading.Refused;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import java.util.Objects;

/** The refusals a round read ends in when a request is missing, gone or unread. */
final class RoundRefusals {

  private RoundRefusals() {}

  static Refused noRequest(String taskId) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.NO_MR, "error: no request linked to " + taskId + " — `ship` first"));
  }

  static Refused changeUnread(String project, String cause) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.UNREADABLE,
            "error: read failed: whether "
                + project
                + " holds a change "
                + RoundMerging.cause(cause)
                + "; the next sweep asks git again"));
  }

  static Refused pending(String taskId, List<String> unshipped) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.PENDING,
            "sweep "
                + taskId
                + ": no request in "
                + String.join(", ", unshipped)
                + " — `ship` again"));
  }

  static Refused gone(TaskRepo repo) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.GONE,
            "error: no such request: " + repo.mrUrl() + " (the host says so)"),
        Objects.requireNonNull(repo.mrUrl()));
  }

  static Refused unreadable(TaskRepo repo, Answer<ReviewFacts> answer) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.UNREADABLE,
            "error: read failed: " + repo.mrUrl() + " " + RoundMerging.cause(answer.failure())));
  }

  static Refused unreadIds(TaskRepo repo, RoundIds ids) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.UNREADABLE,
            "error: read failed: "
                + repo.mrUrl()
                + " "
                + RoundMerging.cause("the host's round ids are unread: " + ids)
                + "; the next sweep reads again"));
  }
}
