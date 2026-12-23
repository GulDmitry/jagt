package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Reported;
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
  private final MessageContexts contexts;
  private final ReportFollowUps followUps;

  public String report(AgentStatusMessage said, String taskId) {
    Optional<Reported> accepted = said.accepted(contexts.contextFor(taskId));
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
    Optional<Reported> note =
        accepted.filter(reply -> followUps.door().notes(taskId, reply.status(), reply.claimed()));
    if (note.isPresent()) {
      return statusReports.report(note.get().status(), note.get().detail(), taskId);
    }
    accepted
        .flatMap(reply -> followUps.door().refusal(taskId, reply.status(), reply.claimed()))
        .ifPresent(why -> {
          followUps.effects().refused(taskId, why);
          throw Refusal.byState(
              "jagt refuses this report: no case takes it as a reply to the step you were sent,"
                  + " so it was not applied and the task is stopped for the human. End your"
                  + " turn.");
        });
    String answer = statusReports.report(said, taskId);
    handedBack.ifPresent(task -> followUps.protectedPaths().stopIfChanged(taskId, task));
    followUps.effects().after(said, taskId);
    accepted.ifPresent(reported -> followUps.effects().linked(reported, taskId));
    return answer;
  }

  /** The rules a session's report is judged by. */
  public MessageContext contextFor(String taskId) {
    return followUps.effects().judged(contexts.sessionContextFor(taskId));
  }
}
