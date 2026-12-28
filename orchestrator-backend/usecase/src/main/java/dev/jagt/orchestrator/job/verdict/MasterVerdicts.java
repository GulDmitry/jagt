package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.config.MasterMove;
import dev.jagt.orchestrator.flow.StepPolicy;
import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.master.FindingIdentity;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterReaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Stage;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.repo.Repos.RecordedRequest;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * What a verdict does. Not ready goes back to the session that wrote the code and a question to the
 * human, whatever the mode; ready moves the task on only where a human said the reviewer stands in
 * for them.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterVerdicts {

  private final StepRelay relay;
  private final MasterShip ship;
  private final MasterClaims claims;
  private final MasterDecisions decisions;
  private final OwedStops owed;

  private static final String REVIEWER = "reviewer: ";

  private static final String REPEAT = " [repeat]";

  /**
   * Answers whether the verdict moved anything, so a caller can say so without reading the file
   * again, and how the records it kept were written.
   */
  public Acted act(
      String taskId, TaskState task, MasterVerdict verdict, ConfigFile.ArbiterConfig config) {
    return OriginContext.as(ActionOrigin.MASTER, () -> judged(taskId, task, verdict, config));
  }

  private Acted judged(
      String taskId, TaskState task, MasterVerdict verdict, ConfigFile.ArbiterConfig config) {
    Reaction reaction =
        MasterReaction.react(
            task, verdict.kind(), config, decisions.settled(task, verdict.round()));
    return switch (reaction) {
      case Reaction.Wait _, Reaction.StopUnowned _ -> Acted.unmoved();
      case Reaction.Return back -> returned(taskId, task, verdict, back.stage() == Stage.PLAN);
      case Reaction.Ask _ ->
          ask(taskId, task, verdict.question())
              ? Acted.moved().and(decisions.returned(task, verdict.round(), List.of()))
              : Acted.unmoved();
      case Reaction.LeaveToHuman left -> left(taskId, task, verdict, left);
      case Reaction.Press press -> pressed(taskId, task, verdict, press, config);
      case null -> throw new IllegalStateException("no reaction to the verdict");
    };
  }

  private Acted left(
      String taskId, TaskState task, MasterVerdict verdict, Reaction.LeaveToHuman left) {
    return switch (left.cause()) {
      case UNREAD_ROUND -> unread(taskId, task, verdict);
      case SHIP_KEPT -> Acted.unmoved().and(decisions.returned(task, verdict.round(), List.of()));
      case PLAN_KEPT, WITHHELD -> Acted.unmoved();
    };
  }

  private Acted pressed(
      String taskId,
      TaskState task,
      MasterVerdict verdict,
      Reaction.Press press,
      ConfigFile.ArbiterConfig config) {
    return switch (press.verb()) {
      case SHIP -> ready(taskId, task, verdict, config);
      case APPROVE_PLAN -> Acted.unmoved();
    };
  }

  /**
   * Nobody asked anything, so the session is told nothing and keeps its status: a plan stays {@code
   * PLAN_PENDING} with its approval the human's.
   */
  private Acted unread(String taskId, TaskState task, MasterVerdict verdict) {
    Writing settled = decisions.returned(task, verdict.round(), List.of());
    log.atWarn()
        .setMessage("master read failed")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("cause", OneLine.clipped(verdict.question()))
        .addKeyValue("effect", "the session keeps its status and the move is the human's")
        .log();
    return Acted.unmoved().and(settled);
  }

  private Acted ready(
      String taskId, TaskState task, MasterVerdict verdict, ConfigFile.ArbiterConfig config) {
    Writing settled = decisions.returned(task, verdict.round(), List.of());
    ShipResult result = ship.ship(taskId, task);
    if (result == ShipResult.SHIPPED) {
      return Acted.moved().and(settled).and(decisions.shipped(task));
    }
    Optional<Writing> noted = decisions.notDue(task, result.cause());
    noted.ifPresent(_ ->
        log.atInfo()
            .setMessage("master ship not due")
            .addKeyValue("task", taskId)
            .addKeyValue("alias", task.ticket().alias())
            .addKeyValue("cause", result.cause())
            .log());
    noted.ifPresent(_ -> heldForNoOne(taskId, result, config));
    Acted held = Acted.unmoved().and(settled).and(noted.orElseGet(Writing.Written::new));
    if (result != ShipResult.HOLDS_EVERYTHING
        || !(task.placement().recorded() instanceof RecordedRequest.Recorded request)) {
      return held;
    }
    claims.waitingOnItsRequest(taskId, request);
    return new Acted(true, held.written());
  }

  private void heldForNoOne(String taskId, ShipResult result, ConfigFile.ArbiterConfig config) {
    if (MasterReaction.notShipped(result, config) instanceof Reaction.StopUnowned unowned) {
      owed.owe(
          taskId, StepPolicy.StopRow.UNOWNED.due(unowned.right().keptByNoOne(unowned.reason())));
    }
  }

  /**
   * Repeats are relayed marked, never dropped; they count toward the round ceiling like any round.
   */
  private Acted returned(String taskId, TaskState task, MasterVerdict verdict, boolean plan) {
    Set<FindingIdentity> repeated = decisions.repeated(task, verdict.round(), verdict.findings());
    List<String> findings =
        verdict.findings().stream()
            .map(said -> repeated.contains(said.identity()) ? said.line() + REPEAT : said.line())
            .toList();
    MasterMove returning = plan ? MasterMove.PLAN_NOT_READY : MasterMove.ROUND_NOT_READY;
    StepRelay.Claim claim =
        claims.reporting(taskId, task, AgentReport.PLAIN, "reviewer: not ready; relayed");
    if (!relay.relay(
        taskId, returning.step(), String.join("\n", findings), StepRelay.Delivery.ROUND, claim)) {
      return Acted.unmoved();
    }
    Writing settled = decisions.returned(task, verdict.round(), verdict.findings());
    String ruled =
        verdict.findings().stream()
            .filter(RoleFinding::settles)
            .map(RoleFinding::line)
            .collect(Collectors.joining("\n"));
    if (!ruled.isEmpty()) {
      settled = settled.and(decisions.record(task, ruled));
    }
    log.atInfo()
        .setMessage("master returns the round")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("findings", verdict.findings().size())
        .log();
    return Acted.moved().and(settled);
  }

  /**
   * The session waits on the answer, so it is told the question, and back at work a hand-back after
   * it is a new round. The report is the one an agent makes when it stops rather than guess.
   */
  private boolean ask(String taskId, TaskState task, String question) {
    StepRelay.Claim claim =
        claims.reporting(taskId, task, AgentReport.QUESTION, REVIEWER + question);
    if (!relay.relay(
        taskId,
        MasterMove.ASKED_HUMAN.step(),
        "The reviewer asked the human: " + question,
        StepRelay.Delivery.CONTEXT,
        claim)) {
      return false;
    }
    log.atInfo()
        .setMessage("master asks")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("question", OneLine.clipped(question))
        .log();
    return true;
  }
}
