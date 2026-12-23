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
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
        accepted.filter(
            reply -> followUps.replies().notes(taskId, reply.status(), reply.claimed()));
    if (note.isPresent()) {
      return statusReports.report(note.get().status(), note.get().detail(), taskId);
    }
    final String answer = statusReports.report(said, taskId);
    handedBack.ifPresent(task -> followUps.protectedPaths().stopIfChanged(taskId, task));
    followUps.effects().after(said, taskId);
    accepted.ifPresent(reported -> followUps.effects().linked(reported, taskId));
    return answer;
  }

  /** The replies the task's open step takes, by status; empty narrows nothing. */
  public Map<TaskStatus, Set<AgentReport>> allowed(String taskId) {
    return followUps.replies().of(taskId);
  }

  /**
   * The rules a session's report is judged by, the replies its open step takes among them. A report
   * valid but for that set is written to the miss log here: the judgement runs once per call.
   */
  public MessageContext contextFor(AgentStatusMessage said, String taskId) {
    MessageContext context =
        followUps
            .effects()
            .judged(contexts.sessionContextFor(taskId))
            .withAllowed(followUps.replies().of(taskId));
    said.accepted(context)
        .filter(reply -> !context.allows(reply.status(), reply.claimed()))
        .ifPresent(reply ->
            stateService
                .task(taskId)
                .ifPresent(task ->
                    followUps
                        .refused()
                        .refused(taskId, task.standing().status(), reply, context.allowed())));
    return context;
  }
}
