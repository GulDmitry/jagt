package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * A session reporting on its own task, whose hand-back must leave the notes the next session starts
 * from, and whose report must be a reply its open turn takes.
 */
@Service
@RequiredArgsConstructor
public class OwnStatusReports {

  private final StateService stateService;
  private final HandBackDue due;
  private final AgentStatusReports statusReports;
  private final CaseDoor door;
  private final ReportEffects effects;

  public String report(AgentStatusMessage said, String taskId) {
    Optional<Reported> accepted = said.accepted(statusReports.contextFor(taskId));
    Optional<TaskState> handedBack =
        accepted
            .map(Reported::status)
            .filter(status -> FlowRules.readByTheArbiter(status) && !FlowRules.holdsPlan(status))
            .flatMap(status -> stateService.task(taskId));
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
    Optional<Reported> note =
        accepted.filter(reply -> door.notes(taskId, reply.status(), reply.claimed()));
    if (note.isPresent()) {
      return statusReports.report(note.get().status(), note.get().detail(), taskId);
    }
    accepted
        .filter(reply -> !door.takes(taskId, reply.status(), reply.claimed()))
        .ifPresent(reply -> {
          // Closed, so the session's next report is not refused for the same step again.
          effects.refused(taskId);
          throw Refusal.byState(
              "jagt refuses this report: no case takes it as a reply to the step you were sent,"
                  + " so it was not applied and the task is stopped for the human. End your"
                  + " turn.");
        });
    String answer = statusReports.report(said, taskId);
    effects.after(said, taskId);
    accepted.ifPresent(reported -> effects.linked(reported, taskId));
    return answer;
  }

  /** The rules a session's report is judged by. */
  public MessageContext contextFor(String taskId) {
    return effects.judged(statusReports.sessionContextFor(taskId));
  }
}
