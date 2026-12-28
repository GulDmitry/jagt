package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.protocol.message.Message;
import dev.jagt.orchestrator.service.HandBack;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * What an agent says about its own task. WHICH task a caller may touch is already decided upstream.
 */
@Service
@Slf4j
public class AgentStatusReports {

  private static final int MAX_MESSAGE = 100;

  private final StateService stateService;
  private final LinkRefusals refusals;
  private final FlowReports flow;
  private final HandBack handBack;
  private final MessageContexts contexts;
  private final ReportedState shaped;

  public AgentStatusReports(
      StateService stateService,
      LinkRefusals refusals,
      FlowReports flow,
      HandBack handBack,
      MessageContexts contexts) {
    this.stateService = stateService;
    this.refusals = refusals;
    this.flow = flow;
    this.handBack = handBack;
    this.contexts = contexts;
    this.shaped = new ReportedState(stateService, flow, handBack);
  }

  /** For jagt's own reports, which carry no outcome of an agent's and no request to link. */
  public String report(TaskStatus status, @Nullable String message, String taskId) {
    AgentStatusMessage said = new AgentStatusMessage(status.name(), message, null, null, Map.of());
    return report(accepted(said, taskId), taskId, handBack::verificationOwed, false);
  }

  /**
   * A session's message that reached the door, closing the turn it answers. It is judged here as
   * well as at the transport, because jagt's own reports and a session's come through the same door
   * and only one of them crossed a wire; the reason is the wire's alone.
   */
  public String report(AgentStatusMessage said, String taskId) {
    return report(accepted(said, taskId), taskId, handBack::verificationOwed, true);
  }

  private String report(
      Reported asked, String taskId, Predicate<TaskState> verificationOwed, boolean closesTurn) {
    Optional<TaskState> current = stateService.task(taskId);
    Reported said = current.map(task -> shaped.withoutForeignLinks(asked, task)).orElse(asked);
    TaskStatus newStatus = said.status();
    Map<String, String> requestsByProject = said.requests();
    AgentReport means = measured(said, current, taskId);
    String shortMessage = OneLine.of(said.detail(), MAX_MESSAGE);
    String url = said.link();
    // What the machine lets this report land on; the agent is told, not left reading its own word
    // back.
    if (said.noPlan()) {
      flow.requireNoPlanAllowed(taskId);
    }
    FlowReports.Landed written =
        flow.report(
                taskId,
                newStatus,
                means,
                shortMessage,
                (was, next) -> shaped.recorded(was, next, url, requestsByProject, said, closesTurn),
                verificationOwed)
            .orElseThrow(() -> Refusal.noSuchTask(taskId));
    if (url != null && HandOverStatuses.outForReview(written.now())) {
      seeHead(taskId);
    }
    if (said.noPlan()) {
      stateService.reduce(taskId, (reducer, task) -> reducer.gates().noPlanDeclared(task));
    }
    TaskStatus previous = written.previous();
    TaskStatus landed = written.now();
    // An agent that stops to ask usually keeps its status, so the message is the only thing that
    // changed.
    boolean askedNow =
        means.asks()
            && !current
                .map(taskState -> taskState.standing().report())
                .orElse(AgentReport.PLAIN)
                .asks();
    ReportLog.change(
        taskId,
        current.map(taskState -> taskState.ticket().alias()).orElse(null),
        previous,
        landed,
        shortMessage,
        means,
        askedNow);
    ReportLog.replacedStop(taskId, current, stateService.task(taskId));
    refusals.onBoard(asked, taskId);
    return answer(taskId, newStatus, landed, shortMessage);
  }

  /** A verification run's own verdict, which owes no further run. */
  public String verified(boolean passed, String message, String taskId) {
    TaskStatus verdict = flow.verified(passed);
    AgentStatusMessage said = new AgentStatusMessage(verdict.name(), message, null, null, Map.of());
    String answer = report(accepted(said, taskId), taskId, _ -> false, false);
    TaskStatus landed =
        stateService.task(taskId).map(taskState -> taskState.standing().status()).orElse(null);
    // A measured verdict the flow turns aside leaves the task held, and the run repeats with
    // nothing to say why.
    if (landed != verdict) {
      log.atError()
          .setMessage("verdict not landed")
          .addKeyValue("task", taskId)
          .addKeyValue("status", landed)
          .addKeyValue("cause", "verdict " + verdict + " turned aside")
          .log();
    }
    return answer;
  }

  private Reported accepted(AgentStatusMessage said, String taskId) {
    MessageContext context = contexts.contextFor(taskId);
    List<Violation> violations = said.reportViolations(context);
    if (!violations.isEmpty()) {
      throw new IllegalArgumentException(Message.refusal(violations));
    }
    return said.accepted(context).orElseThrow();
  }

  private String answer(
      String taskId, TaskStatus asked, TaskStatus landed, @Nullable String shortMessage) {
    String said = shortMessage == null ? "" : " (" + shortMessage + ")";
    if (landed != asked && !StageStatuses.awaitingVerification(landed)) {
      return "Task "
          + taskId
          + " stays "
          + landed
          + ": that one is a human's to move on from. Your line"
          + " was recorded"
          + said;
    }
    String next =
        StageStatuses.awaitingVerification(landed)
            ? "; verification runs first, and the arbiter reads this round once it passes; end your"
                + " turn"
            : "; the arbiter reads this round next; end your turn";
    String early =
        landed == asked || StageStatuses.awaitsReview(asked)
            ? ""
            : ": a push or request goes only after a passed verification run";
    return "Task "
        + taskId
        + " -> "
        + landed
        + early
        + said
        + (handBack.arbiterReads(landed) ? next : "");
  }

  /**
   * What this report means. NO_CHANGES is MEASURED: a round that holds work is a diff for the human
   * to read, and a hand-back with nothing to ship changed nothing, whatever was claimed.
   */
  private AgentReport measured(Reported said, Optional<TaskState> task, String taskId) {
    AgentReport claimed = said.claimed();
    if (task.isEmpty()) {
      return claimed;
    }
    TaskState state = task.get();
    if (claimed == AgentReport.NO_CHANGES && holdsWork(said, state)) {
      overruled(taskId, state, "work held", "round recorded with a diff");
      return AgentReport.PLAIN;
    }
    if (claimed == AgentReport.PLAIN
        && StageStatuses.awaitsReview(said.status())
        && handBack.nothingToShip(state)) {
      overruled(taskId, state, "nothing to ship", "round recorded as no changes");
      return AgentReport.NO_CHANGES;
    }
    return claimed;
  }

  private boolean holdsWork(Reported said, TaskState task) {
    boolean unshippedWork =
        StageStatuses.awaitsReview(said.status())
            && !task.placement().hasReviewRequest()
            && !handBack.nothingToShip(task);
    return handBack.anyUncommitted(task) || unshippedWork;
  }

  private static void overruled(String taskId, TaskState task, String cause, String effect) {
    log.atInfo()
        .setMessage("report overruled")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("cause", cause)
        .addKeyValue("effect", effect)
        .log();
  }

  private void seeHead(String taskId) {
    Optional<TaskState> started = stateService.task(taskId);
    started
        .map(handBack::pushedTips)
        .ifPresent(tip ->
            stateService.reduce(
                taskId,
                (reducer, task) ->
                    reducer
                        .turns()
                        .observed(
                            task,
                            Generation.of(Generation.Kind.HEAD, started.orElseThrow()),
                            seen -> reducer.hosts().headSeen(seen, tip))));
  }
}
