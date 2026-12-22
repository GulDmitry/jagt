package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.repo.ChangeUnread;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
      return Optional.of(
          new Refused(
              new SweepResult(
                  SweepResult.Kind.UNREADABLE,
                  "error: read failed: whether "
                      + unread.project()
                      + " holds a change "
                      + RoundMerging.cause(Causes.of(unread))
                      + "; the next sweep asks git again")));
    }
    return unshipped.isEmpty()
        ? Optional.empty()
        : Optional.of(
            new Refused(
                new SweepResult(
                    SweepResult.Kind.PENDING,
                    "sweep "
                        + taskId
                        + ": no request in "
                        + String.join(", ", unshipped)
                        + " — `ship` again")));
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
            .toList();
    if (reviewed.isEmpty()) {
      return noRequest(taskId);
    }
    Optional<Refused> unshipped = unshipped(taskId, task.orElseThrow());
    if (unshipped.isPresent()) {
      return unshipped.get();
    }
    // One unreadable request fails the WHOLE sweep: half a task's repositories cannot say "green".
    // Taken before the host is asked: a push between the two leaves the read under the older
    // commit, which only hides it.
    String tip = owed.pushedTips(taskId);
    List<TaskRepo> kept = new ArrayList<>();
    List<ReviewFacts> rounds = new ArrayList<>();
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
      if (read.get().request().merged()) {
        mergedRequests.hostSaidMerged(
            taskId,
            Objects.requireNonNull(repo.project()),
            Generation.of(Generation.Kind.ROUND, started));
      }
      kept.add(repo);
      rounds.add(read.get());
    }
    return kept.isEmpty()
        ? noRequest(taskId)
        : roundOf(taskId, kept, rounds, tip, Generation.of(Generation.Kind.HEAD, started));
  }

  private Answer<ReviewFacts> readRequest(String taskId, TaskRepo repo) {
    return reviewRound.read(
        new TaskProject(taskId, Objects.requireNonNull(repo.project())),
        Objects.requireNonNull(repo.mrUrl()));
  }

  private static Refused unreadable(TaskRepo repo, Answer<ReviewFacts> answer) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.UNREADABLE,
            "error: read failed: " + repo.mrUrl() + " " + RoundMerging.cause(answer.failure())));
  }

  private static Refused gone(TaskRepo repo) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.GONE,
            "error: no such request: " + repo.mrUrl() + " (the host says so)"),
        Objects.requireNonNull(repo.mrUrl()));
  }

  private boolean leaves(String taskId, TaskRepo repo, ReviewFacts read) {
    return read.request().exists()
        && read.request().closed()
        && mergedRequests.hostSaidClosed(taskId, repo);
  }

  private static boolean standing(ReviewFacts read) {
    return read.request().exists() && !read.request().closed();
  }

  private static Refused noRequest(String taskId) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.NO_MR, "error: no request linked to " + taskId + " — `ship` first"));
  }

  private static Round roundOf(
      String taskId, List<TaskRepo> kept, List<ReviewFacts> read, String tip, Generation head) {
    List<ReviewFacts> rounds =
        kept.size() == 1
            ? read
            : IntStream.range(0, kept.size())
                .mapToObj(i ->
                    RoundMerging.named(Objects.requireNonNull(kept.get(i).project()), read.get(i)))
                .toList();
    return new Round(
        new TaskProject(taskId, RoundMerging.checkedProject(kept, rounds)),
        kept.stream().map(TaskRepo::mrUrl).collect(Collectors.joining(", ")),
        RoundMerging.merged(rounds),
        tip,
        head);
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
   * readAt} the head the task had when the read began.
   */
  public record Round(
      TaskProject task, String mrUrl, ReviewFacts facts, String tip, Generation readAt)
      implements ReadOutcome {

    /** What the round's own read says of the checks: the word the sweep decides and relays by. */
    public String said() {
      return RoundRecord.orUnknown(facts.pipeline().status());
    }
  }
}
