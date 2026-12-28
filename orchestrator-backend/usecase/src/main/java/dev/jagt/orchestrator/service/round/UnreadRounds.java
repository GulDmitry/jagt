package dev.jagt.orchestrator.service.round;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Logs each read whose round ids stayed unread, and asks the human once on the third in a row; a
 * readable round ends the run.
 */
@Service
@RequiredArgsConstructor
public class UnreadRounds {

  private static final int ASKED_AT = 3;

  private final StateService stateService;
  private final StandingClaims claims;

  /** The refusal of a sweep whose ids are unread, the read logged first. */
  RoundReading.Refused refused(String taskId, TaskRepo repo, RoundIds ids) {
    if (ids instanceof RoundIds.Unread unread) {
      unread(taskId, Objects.requireNonNull(repo.mrUrl()), unread.cause());
    }
    return RoundRefusals.unreadIds(repo, ids);
  }

  void unread(String taskId, String request, Observation.Cause cause) {
    AtomicBoolean third = new AtomicBoolean();
    stateService.reduce(
        taskId,
        (reducer, task) -> {
          RoundTrail grown = task.round().trailOrNone().withUnread(cause);
          third.set(grown.unread().size() == ASKED_AT && !task.standing().report().asks());
          return reducer.records().unreadNoted(task, cause);
        });
    if (third.get()) {
      claims.ask(taskId, AgentReport.QUESTION, question(request, cause));
    }
  }

  void readable(String taskId) {
    stateService.reduce(taskId, (reducer, task) -> reducer.records().unreadCleared(task));
  }

  private static String question(String request, Observation.Cause cause) {
    return "jagt read the review round of "
        + request
        + " unread "
        + ASKED_AT
        + " times running: "
        + causeAndFix(cause)
        + " The next sweep reads again; a readable round ends this.";
  }

  private static String causeAndFix(Observation.Cause cause) {
    return switch (cause) {
      case UNPARSED ->
          "the host names no id jagt can read (a red check with no failing job, or a command"
              + " host with no `notesCommand`). Fix: set `notesCommand`, or let the host name"
              + " the failing job.";
      case CAPPED ->
          "the host holds more discussion pages than one read takes. Fix: resolve or close"
              + " threads on the request.";
      case UNREACHED ->
          "jagt could not reach the host. Fix: check the code-host CLI sign-in and the network.";
      case FAILED -> "the host read failed. Fix: check the code-host CLI sign-in and the network.";
    };
  }
}
