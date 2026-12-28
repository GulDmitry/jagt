package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.config.MasterMove;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterReaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.service.plan.PlanApproval;
import dev.jagt.orchestrator.service.plan.Unplaceable;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** A plan the Master found holds: approved where a human said the reviewer stands in for them. */
@Service
@RequiredArgsConstructor
@Slf4j
class MasterPlanVerdicts {

  private static final String PLAN_ANSWERED =
      "The Master read plan.md against the ticket and answered your question,"
          + " standing in for the human:\n";

  private final StepRelay relay;
  private final MasterClaims claims;
  private final MasterDecisions decisions;
  private final PlanApproval approval;

  Acted holds(
      String taskId, TaskState task, MasterVerdict verdict, ConfigFile.ArbiterConfig config) {
    return OriginContext.as(ActionOrigin.MASTER, () -> decided(taskId, task, verdict, config));
  }

  private Acted decided(
      String taskId, TaskState task, MasterVerdict verdict, ConfigFile.ArbiterConfig config) {
    Reaction reaction =
        MasterReaction.react(
            task, verdict.kind(), config, decisions.settled(task, verdict.round()));
    return switch (reaction) {
      case Reaction.Press _ -> go(taskId, task, verdict);
      case Reaction.LeaveToHuman _ -> Acted.unmoved().and(leave(taskId, task, verdict));
      case Reaction.Wait _, Reaction.Return _, Reaction.Ask _, Reaction.StopUnowned _ ->
          Acted.unmoved();
      case null -> throw new IllegalStateException("no reaction to the verdict");
    };
  }

  private Writing leave(String taskId, TaskState task, MasterVerdict verdict) {
    Writing settled = decisions.returned(task, verdict.round(), List.of());
    log.atInfo()
        .setMessage("master leaves the plan")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("cause", "the plan's approval is the human's")
        .addKeyValue("effect", "the plan waits for the human")
        .log();
    return settled;
  }

  private Acted go(String taskId, TaskState task, MasterVerdict verdict) {
    TaskState standing = advised(taskId, task, verdict);
    StepRelay.Claim claim =
        claims.reporting(taskId, standing, AgentReport.PLAIN, "master: the plan holds");
    try {
      if (!approval.approve(
          taskId, "The Master read plan.md against the ticket, standing in for the human", claim)) {
        return Acted.unmoved().and(decisions.returned(task, verdict.round(), List.of()));
      }
    } catch (Unplaceable unplaceable) {
      return revise(taskId, task, standing, verdict, unplaceable.revision());
    } catch (Refusal _) {
      log.atInfo()
          .setMessage("master approval refused")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", "plan not headed verdict: sound on an outside-opened task")
          .addKeyValue("effect", "the plan waits for the human")
          .log();
      return Acted.unmoved().and(decisions.returned(task, verdict.round(), List.of()));
    }
    Writing settled = decisions.returned(task, verdict.round(), List.of());
    log.atInfo()
        .setMessage("master approves the plan")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .log();
    return Acted.moved().and(settled);
  }

  /** jagt.yml is the human's, so a plan naming what it lacks goes back to its author. */
  private Acted revise(
      String taskId, TaskState task, TaskState standing, MasterVerdict verdict, String revision) {
    StepRelay.Claim claim =
        claims.reporting(taskId, standing, AgentReport.PLAIN, "reviewer: not ready; relayed");
    if (!relay.relay(
        taskId, MasterMove.PLAN_NOT_READY.step(), revision, StepRelay.Delivery.ROUND, claim)) {
      return Acted.unmoved();
    }
    Writing settled = decisions.returned(task, verdict.round(), List.of());
    log.atInfo()
        .setMessage("master returns an unplaceable plan")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .log();
    return Acted.moved().and(settled);
  }

  /**
   * The task as it stands once the plan's question is answered, which opens a turn of its own and
   * moves no status.
   */
  private TaskState advised(String taskId, TaskState task, MasterVerdict verdict) {
    if (!task.standing().report().asks() || verdict.advice().isEmpty()) {
      return task;
    }
    AtomicReference<TaskState> after = new AtomicReference<>(task);
    relay.relay(
        taskId,
        MasterMove.PLAN_ANSWERED.step(),
        PLAN_ANSWERED
            + verdict.advice().stream().map(RoleFinding::line).collect(Collectors.joining("\n")),
        StepRelay.Delivery.CONTEXT,
        claims.opening(taskId, task, after));
    return after.get();
  }
}
