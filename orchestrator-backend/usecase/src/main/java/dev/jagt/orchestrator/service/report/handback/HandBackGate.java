package dev.jagt.orchestrator.service.report.handback;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.PartSessions;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.ReportRequests;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** A hand-back is let through only with the notes the next session starts from. */
@Component
@RequiredArgsConstructor
public class HandBackGate {

  private final StateService stateService;
  private final HandBackDue due;
  private final ProtectedHandBack protectedPaths;
  private final PartSessions parts;
  private final ReportRequests requests;

  /** The answer to a part's hand-back while other parts still run; empty once the task moves on. */
  public Optional<String> partEnded(AgentStatusMessage said, String taskId) {
    String part = said.request().part();
    TaskStatus claimed = said.parsedStatus();
    boolean handsBack = claimed != null && claimed.awaitsReview();
    if (part == null || !handsBack || !parts.holds(taskId, part) || parts.ended(taskId, part)) {
      return Optional.empty();
    }
    return Optional.of(
        "Part " + part + " ended; the task moves on when every part ended. End your turn.");
  }

  /** The task a reply hands back, or empty for a reply that hands nothing back. */
  public Optional<TaskState> admit(Optional<Reported> accepted, String taskId) {
    Optional<TaskState> handedBack =
        accepted
            .map(Reported::status)
            .filter(status ->
                StandInStatuses.readByTheArbiter(status) && !StageStatuses.holdsPlan(status))
            .flatMap(_ -> stateService.task(taskId));
    handedBack
        .flatMap(due::invalid)
        .ifPresent(invalid -> {
          throw new IllegalArgumentException(invalid);
        });
    handedBack
        .flatMap(task -> due.owed(taskId, task))
        .ifPresent(owed -> {
          throw Refusal.byState(owed);
        });
    return handedBack;
  }

  /**
   * The report with the requests jagt opened itself, where a project ships by jagt, and those the
   * host holds from the task's branch, where the session ships and named none.
   */
  public AgentStatusMessage shipped(AgentStatusMessage said, String taskId) {
    return requests.carried(said, taskId);
  }

  public void landed(String taskId, TaskState task) {
    protectedPaths.stopIfChanged(taskId, task);
  }
}
