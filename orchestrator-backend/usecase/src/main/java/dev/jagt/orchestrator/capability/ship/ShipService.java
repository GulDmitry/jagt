package dev.jagt.orchestrator.capability.ship;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.RepliesInstruction;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.worktree.change.TargetBranch;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.review.ReviewRequestTitle;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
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
  private final WorktreeChanges changes;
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
    String title =
        task.ticket().ticketUrl() == null
            ? null
            : ReviewRequestTitle.expand(
                config.codeReview().mrTitlePatternOrDefault(), taskId, task.ticket().title());

    List<ShipTarget> targets = targets(task, config);
    List<ShipTarget> carrying = targets.stream().filter(this::carries).toList();
    if (carrying.isEmpty()) {
      return Outcome.nothing(
          "ship " + taskId + ": nothing to ship — no repository of this task holds" + " work");
    }
    Optional<String> unrecorded =
        carrying.stream()
            .map(target -> unrecordedBase(taskId, target))
            .flatMap(Optional::stream)
            .findFirst();
    if (unrecorded.isPresent()) {
      return Outcome.nothing(
          "ship "
              + taskId
              + ": HEAD holds commits of "
              + unrecorded.get()
              + " that the target lacks, and no base was recorded for it; rebase"
              + " onto it and call retarget_task with it, or drop those commits");
    }
    List<String> idle =
        targets.stream()
            .filter(target -> !carrying.contains(target))
            .map(ShipTarget::project)
            .toList();
    if (!doors
        .relay()
        .write(
            taskId,
            Step.SHIP,
            ShipFacts.of(title, taskId, carrying, targets.size() > 1, repliesStep(taskId, config)),
            SessionStanding.of(task))) {
      return notSent(taskId, task);
    }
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

  /**
   * One already in review stays in whatever it holds: a later commit and the drafted replies both
   * go there.
   */
  private boolean carries(ShipTarget target) {
    return target.hasRequest()
        || changes.holdsWork(target.project(), target.worktreePath(), target.targetBranch());
  }

  private Optional<String> unrecordedBase(String taskId, ShipTarget target) {
    return changes.unrecordedBase(
        target.project(), target.worktreePath(), target.targetBranch(), taskId);
  }

  private List<ShipTarget> targets(TaskState task, ConfigFile config) {
    return task.repos().stream()
        .map(repo ->
            new ShipTarget(
                Objects.requireNonNull(repo.project()),
                Objects.requireNonNull(repo.worktreePath()),
                TargetBranch.of(
                    task, configService.project(Objects.requireNonNull(repo.project()))),
                repo.hasReviewRequest(),
                !config.hasNoCodeHost(repo.project()),
                !configService.project(repo.project()).gitRemote().local()))
        .toList();
  }

  private String repliesStep(String taskId, ConfigFile config) {
    return replyInstruction
        .repliesStep(taskId, config)
        .orElseGet(() -> ShipReplies.step(config, replyInstruction.postsPersonReplies(config)));
  }
}
