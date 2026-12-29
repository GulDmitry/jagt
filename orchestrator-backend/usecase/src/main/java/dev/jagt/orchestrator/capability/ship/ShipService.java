package dev.jagt.orchestrator.capability.ship;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.DraftBlocks;
import dev.jagt.orchestrator.service.turn.RepliesInstruction;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.ticket.ReviewRequestTitle;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * {@code ship} — the human's approval, executed. The work is the agent's, in every repository
 * holding work or already in review; the status only leaves SHIPPING when the agent reports the
 * requests back.
 */
@Service
@RequiredArgsConstructor
public class ShipService {

  private final StateService stateService;
  private final ConfigService configService;
  private final StepDoors doors;
  private final ShipReview review;
  private final RepliesInstruction replyInstruction;

  /** One ship at a time per task: two clicks in a row would relay the same instruction twice. */
  private final Set<String> inFlight = ConcurrentHashMap.newKeySet();

  public Outcome ship(String taskIdOrAlias) {
    String taskId = stateService.canonicalTaskId(taskIdOrAlias);
    if (!inFlight.add(taskId)) {
      return Outcome.nothing("ship " + taskId + ": already running — wait for it to finish");
    }
    try {
      return shipExclusively(taskId);
    } finally {
      inFlight.remove(taskId);
    }
  }

  private Outcome shipExclusively(String taskId) {
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
    ConfigFile config = configService.load();
    ShipReview.Review found = review.of(taskId, task, config);
    Outcome refusal = found.refusal();
    if (refusal != null) {
      return refusal;
    }
    List<ShipTarget> carrying = found.carrying();
    String title = requestTitle(task, config, taskId);
    if (!doors
        .relay()
        .write(
            taskId,
            Step.SHIP,
            ShipFacts.of(
                title,
                taskId,
                carrying,
                found.targets().size() > 1,
                repliesStep(taskId, task, config),
                review.description(task, config)),
            SessionStanding.of(task))) {
      return notSent(taskId, task);
    }
    List<String> idle =
        found.targets().stream()
            .filter(target -> !carrying.contains(target))
            .map(ShipTarget::project)
            .toList();
    return relayed(taskId, config, carrying, idle);
  }

  private static Outcome relayed(
      String taskId, ConfigFile config, List<ShipTarget> carrying, List<String> idle) {
    boolean requests = carrying.stream().anyMatch(ShipTarget::hosted);
    return Outcome.relayed(
        "ship "
            + taskId
            + ": relayed to the agent; SHIPPING until it reports the"
            + (requests ? " request" + (carrying.size() > 1 ? "s" : "") : " push")
            + (idle.isEmpty() ? "" : "; nothing to ship in " + String.join(", ", idle))
            + (config.codeReview().postReviewRepliesOrDefault()
                ? ""
                : "; review_replies.md is yours to post (postReviewReplies=false)"),
        "shipping");
  }

  private Outcome notSent(String taskId, TaskState task) {
    return doors
        .standing()
        .waitingOn(taskId, Step.SHIP)
        .map(reach ->
            Outcome.nothing(
                "ship "
                    + taskId
                    + ": waits on "
                    + reach
                    + "; it runs again once a read through that seam succeeds"))
        .orElseGet(() ->
            Outcome.nothing(
                "ship "
                    + taskId
                    + ": no case sends ship at "
                    + task.standing().status()
                    + ", so the session was not told; see misses.jsonl"));
  }

  private static @Nullable String requestTitle(TaskState task, ConfigFile config, String taskId) {
    return task.ticket().ticketUrl() == null
        ? null
        : ReviewRequestTitle.expand(
            config.codeReview().mrTitlePatternOrDefault(), taskId, task.ticket().title());
  }

  private String repliesStep(String taskId, TaskState task, ConfigFile config) {
    return replyInstruction
        .repliesStep(taskId, config)
        .orElseGet(() ->
            ShipReplies.step(config, replyInstruction.postsPersonReplies(config))
                + ShipReplies.skipping(config, DraftBlocks.postedNotes(task)));
  }
}
