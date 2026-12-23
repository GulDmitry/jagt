package dev.jagt.orchestrator.service.plan;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.turn.Step;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The one way a plan is approved, whoever read it: the gate opens and the session is told to start.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlanApproval {

  private final StateService stateService;
  private final StepRelay relay;
  private final StepStanding stepStanding;
  private final CaseDoor door;
  private final ApprovedPlan plan;

  /**
   * Whether the session was told anything new; the gate is open either way, unless no case allowed
   * the approval.
   */
  public boolean approve(String taskId, String reader) {
    return approve(taskId, reader, null);
  }

  /**
   * The same under a claim, which opens the gate in its own write, so a task that moved on keeps
   * its gate.
   */
  public boolean approve(String taskId, String reader, StepRelay.@Nullable Claim claim) {
    String id = stateService.canonicalTaskId(taskId);
    if (claim != null) {
      stepStanding.requireStanding(id, Step.PLAN, claim);
    }
    if (!door.presses(id, TaskAction.APPROVE_PLAN.id())) {
      return false;
    }
    stateService
        .task(id)
        .flatMap(task ->
            stateService
                .reducer()
                .gates()
                .refusedApproval(task, OriginContext.current(), () -> plan.sound(id)))
        .ifPresent(why -> {
          throw new Refusal(Refusal.Code.NOT_AVAILABLE, why);
        });
    boolean placed = plan.settle(id);
    SessionStanding read =
        stateService.task(id).map(SessionStanding::of).orElse(SessionStanding.ABSENT);
    boolean composed = plan.composed(id);
    if (claim == null || composed) {
      stateService.reduce(id, (reducer, task) -> reducer.gates().planApproved(task));
    }
    boolean told = composed || relayed(id, reader, placed, claim, read);
    if (claim != null && !told) {
      stateService.reduce(id, (reducer, task) -> reducer.gates().planApproved(task));
    }
    if (composed) {
      plan.openParts(id);
    }
    plan.leave(id);
    log.atInfo()
        .setMessage("plan approved")
        .addKeyValue("task", id)
        .addKeyValue("reader", reader)
        .log();
    return told;
  }

  private boolean relayed(
      String id,
      String reader,
      boolean placed,
      StepRelay.@Nullable Claim claim,
      SessionStanding read) {
    String facts = reader + ": the plan holds.";
    return claim == null
        ? relay.relay(id, Step.PLAN, facts, delivery(placed), read)
        : relay.relay(id, Step.PLAN, facts, delivery(placed), opened(claim));
  }

  /** A task just placed starts a fresh session in its new primary: its plan carries the context. */
  private static StepRelay.Delivery delivery(boolean placed) {
    return placed ? StepRelay.Delivery.UNDER_FRESH : StepRelay.Delivery.CONTEXT;
  }

  private StepRelay.Claim opened(StepRelay.Claim claim) {
    return new StepRelay.Claim(
        claim.read(),
        opens ->
            claim
                .write()
                .apply(task -> stateService.reducer().gates().planApproved(opens.apply(task))),
        claim.undo());
  }
}
