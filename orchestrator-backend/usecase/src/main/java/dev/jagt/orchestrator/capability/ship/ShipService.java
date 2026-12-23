package dev.jagt.orchestrator.capability.ship;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.RepliesInstruction;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.verify.RequiredChecks;
import dev.jagt.orchestrator.service.worktree.change.TargetBranch;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.ticket.ReviewRequestTitle;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
    List<ShipTarget> targets = targets(task, config);
    Map<ShipTarget, RepoChange> changes = readChanges(targets);
    Optional<Outcome> unreadable = unreadableRefusal(taskId, changes);
    if (unreadable.isPresent()) {
      return unreadable.get();
    }
    List<ShipTarget> carrying =
        targets.stream().filter(target -> carries(target, changes)).toList();
    if (carrying.isEmpty()) {
      return Outcome.nothing(
          "ship " + taskId + ": nothing to ship — no repository of this task holds" + " work");
    }
    Optional<Outcome> unrun = requiredChecksRefusal(taskId, task, carrying);
    if (unrun.isPresent()) {
      return unrun.get();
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
    String title = requestTitle(task, config, taskId);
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

  private Optional<Outcome> requiredChecksRefusal(
      String taskId, TaskState task, List<ShipTarget> carrying) {
    List<String> unverified = task.checks().unverified();
    return carrying.stream()
        .map(target ->
            Map.entry(
                target.project(),
                RequiredChecks.notRun(
                    configService.project(target.project()).requiredChecks(), unverified)))
        .filter(unrun -> !unrun.getValue().isEmpty())
        .findFirst()
        .map(unrun ->
            Outcome.nothing(
                "ship "
                    + taskId
                    + ": required check "
                    + RequiredChecks.named(unrun.getValue())
                    + " of "
                    + unrun.getKey()
                    + " is unverified; nothing is relayed"));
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
  private static boolean carries(ShipTarget target, Map<ShipTarget, RepoChange> changes) {
    if (target.hasRequest()) {
      return true;
    }
    return switch (changes.get(target)) {
      case RepoChange.Read read -> read.holdsWork();
      case RepoChange.Unreadable unreadable -> true;
      case null -> throw new IllegalStateException("no snapshot of " + target.project());
    };
  }

  private static @Nullable String requestTitle(TaskState task, ConfigFile config, String taskId) {
    return task.ticket().ticketUrl() == null
        ? null
        : ReviewRequestTitle.expand(
            config.codeReview().mrTitlePatternOrDefault(), taskId, task.ticket().title());
  }

  private static Optional<Outcome> unreadableRefusal(
      String taskId, Map<ShipTarget, RepoChange> changes) {
    return changes.values().stream()
        .filter(RepoChange.Unreadable.class::isInstance)
        .map(RepoChange.Unreadable.class::cast)
        .findFirst()
        .map(unreadable ->
            Outcome.nothing(
                "ship "
                    + taskId
                    + ": git cannot read "
                    + unreadable.project().value()
                    + " ("
                    + unreadable.cause()
                    + "); nothing is relayed until it answers"));
  }

  private Map<ShipTarget, RepoChange> readChanges(List<ShipTarget> targets) {
    Map<ShipTarget, RepoChange> changes = new LinkedHashMap<>();
    for (ShipTarget target : targets) {
      if (!target.hasRequest()) {
        changes.put(
            target,
            this.changes.snapshot(target.project(), target.worktreePath(), target.targetBranch()));
      }
    }
    return changes;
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
                repo.hasReviewRequest() && !repo.finished(),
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
