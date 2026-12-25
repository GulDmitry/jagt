package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.service.round.RoundRefusals.changeUnread;
import static dev.jagt.orchestrator.service.round.RoundRefusals.gone;
import static dev.jagt.orchestrator.service.round.RoundRefusals.noRequest;
import static dev.jagt.orchestrator.service.round.RoundRefusals.pending;
import static dev.jagt.orchestrator.service.round.RoundRefusals.unreadable;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.repo.ChangeUnread;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Every request of a task read into ONE round, or the reason there is no round to judge. */
@Service
@RequiredArgsConstructor
@Slf4j
public class RoundReading {

  private final StateService stateService;
  private final ReviewRound reviewRound;
  private final MergedRequests mergedRequests;
  private final OwedRequests owed;
  private final UnreadRounds unreadRounds;

  /** A change with no request is work nobody is reviewing, so the round cannot be called clean. */
  private Optional<Refused> unshipped(String taskId, TaskState task) {
    List<String> unshipped;
    try {
      unshipped = owed.owingRequest(task);
    } catch (ChangeUnread unread) {
      log.atWarn()
          .setMessage("change read failed")
          .addKeyValue("task", taskId)
          .addKeyValue("project", unread.project())
          .addKeyValue("cause", Causes.of(unread))
          .addKeyValue("effect", "the sweep reads no request until git answers")
          .log();
      return Optional.of(changeUnread(unread.project(), Causes.of(unread)));
    }
    return unshipped.isEmpty() ? Optional.empty() : Optional.of(pending(taskId, unshipped));
  }

  public ReadOutcome read(String taskId) {
    return stateService
        .task(taskId)
        .map(started -> read(taskId, started))
        .orElseGet(() -> noRequest(taskId));
  }

  private ReadOutcome read(String taskId, TaskState started) {
    mergedRequests.refresh(taskId);
    Optional<TaskState> task = stateService.task(taskId);
    List<TaskRepo> reviewed =
        task.map(TaskState::repos).orElse(List.of()).stream()
            .filter(TaskRepo::hasReviewRequest)
            .filter(repo -> !repo.finished())
            .toList();
    ReadOutcome before = beforeSweep(taskId, reviewed, task);
    if (before != null) {
      return before;
    }
    List<TaskRepo> kept = new ArrayList<>();
    List<ReviewFacts> rounds = new ArrayList<>();
    List<RoundIds.Read> idsRead = new ArrayList<>();
    // One unreadable request fails the WHOLE sweep: half a task's repositories cannot say "green".
    // Taken before the host is asked: a push between the two leaves the read under the older
    // commit, which only hides it.
    final String tip = owed.pushedTips(taskId);
    for (TaskRepo repo : reviewed) {
      Answer<ReviewFacts> answer = readRequest(taskId, repo);
      Optional<ReviewFacts> read = answer.facts();
      if (read.isEmpty()) {
        return unreadable(repo, answer);
      }
      if (leaves(taskId, repo, read.get())) {
        continue;
      }
      if (!standing(read.get())) {
        return gone(repo);
      }
      if (mergedOnHost(taskId, repo, read.get(), started)) {
        continue;
      }
      RoundIds ids =
          reviewRound.roundIds(
              project(taskId, repo), Objects.requireNonNull(repo.mrUrl()), read.get());
      if (!(ids instanceof RoundIds.Read named)) {
        return unreadRounds.refused(taskId, repo, ids);
      }
      kept.add(repo);
      rounds.add(read.get());
      idsRead.add(named);
    }
    return merged(taskId, kept, rounds, idsRead, tip, started);
  }

  private ReadOutcome merged(
      String taskId,
      List<TaskRepo> kept,
      List<ReviewFacts> rounds,
      List<RoundIds.Read> idsRead,
      String tip,
      TaskState started) {
    if (kept.isEmpty()) {
      return noRequest(taskId);
    }
    unreadRounds.readable(taskId);
    return RoundMerging.round(
        taskId, kept, rounds, idsRead, tip, Generation.of(Generation.Kind.HEAD, started));
  }

  private @Nullable ReadOutcome beforeSweep(
      String taskId, List<TaskRepo> reviewed, Optional<TaskState> task) {
    if (reviewed.isEmpty()) {
      return noRequest(taskId);
    }
    return unshipped(taskId, task.orElseThrow()).orElse(null);
  }

  private static TaskProject project(String taskId, TaskRepo repo) {
    return new TaskProject(taskId, Objects.requireNonNull(repo.project()));
  }

  private Answer<ReviewFacts> readRequest(String taskId, TaskRepo repo) {
    return reviewRound.read(project(taskId, repo), Objects.requireNonNull(repo.mrUrl()));
  }

  private boolean mergedOnHost(String taskId, TaskRepo repo, ReviewFacts read, TaskState started) {
    if (read.request().merged()) {
      mergedRequests.hostSaidMerged(
          taskId,
          Objects.requireNonNull(repo.project()),
          Generation.of(Generation.Kind.ROUND, started));
    }
    return read.request().merged();
  }

  private boolean leaves(String taskId, TaskRepo repo, ReviewFacts read) {
    return read.request().exists()
        && read.request().closed()
        && mergedRequests.hostSaidClosed(taskId, repo);
  }

  private static boolean standing(ReviewFacts read) {
    return read.request().exists() && !read.request().closed();
  }

  public sealed interface ReadOutcome {}

  /**
   * {@code request} is the address of the one request the refusal is about, blank where it is about
   * none.
   */
  public record Refused(SweepResult result, String request) implements ReadOutcome {

    public Refused(SweepResult result) {
      this(result, "");
    }
  }

  /**
   * {@code task} names the repository whose pipeline the round's checks and failed jobs are; {@code
   * readAt} the head the task had when the read began; {@code ids} are the host's own, whole,
   * naming the round.
   */
  public record Round(
      TaskProject task,
      String mrUrl,
      ReviewFacts facts,
      RoundIds ids,
      String tip,
      Generation readAt)
      implements ReadOutcome {

    /** What the round's own read says of the checks: the word the sweep decides and relays by. */
    public String said() {
      return RoundRecord.orUnknown(facts.pipeline().status());
    }
  }
}
