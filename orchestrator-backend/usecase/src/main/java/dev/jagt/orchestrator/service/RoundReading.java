package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.repo.ChangeUnread;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.ArrayList;
import java.util.Comparator;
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

  private static final int ONE_ROUND = 1;
  private static final int CAUSE_LIMIT = 200;

  private final StateService stateService;
  private final ReviewRound reviewRound;
  private final MergedRequests mergedRequests;

  /** A change with no request is work nobody is reviewing, so the round cannot be called clean. */
  private Optional<Refused> unshipped(String taskId, TaskState task) {
    List<String> unshipped;
    try {
      unshipped = mergedRequests.owingRequest(task);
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
                      + cause(Causes.of(unread))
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
    String tip = mergedRequests.pushedTips(taskId);
    List<TaskRepo> kept = new ArrayList<>();
    List<ReviewFacts> rounds = new ArrayList<>();
    for (TaskRepo repo : reviewed) {
      Answer<ReviewFacts> answer =
          reviewRound.read(
              taskId, Objects.requireNonNull(repo.project()), Objects.requireNonNull(repo.mrUrl()));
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
        : roundOf(kept, rounds, tip, Generation.of(Generation.Kind.HEAD, started));
  }

  private static Refused unreadable(TaskRepo repo, Answer<ReviewFacts> answer) {
    return new Refused(
        new SweepResult(
            SweepResult.Kind.UNREADABLE,
            "error: read failed: " + repo.mrUrl() + " " + cause(answer.failure())));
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
      List<TaskRepo> kept, List<ReviewFacts> read, String tip, Generation head) {
    List<ReviewFacts> rounds =
        kept.size() == 1
            ? read
            : IntStream.range(0, kept.size())
                .mapToObj(i -> named(Objects.requireNonNull(kept.get(i).project()), read.get(i)))
                .toList();
    return new Round(
        checkedProject(kept, rounds),
        kept.stream().map(TaskRepo::mrUrl).collect(Collectors.joining(", ")),
        merged(rounds),
        tip,
        head);
  }

  private static String checkedProject(List<TaskRepo> kept, List<ReviewFacts> rounds) {
    return Objects.toString(kept.get(rounds.indexOf(worstChecks(rounds))).project(), "");
  }

  static String cause(String failure) {
    String line = failure.strip().replaceAll("\\s+", " ");
    return line.isEmpty()
        ? "(cause in the log)"
        : "— " + (line.length() > CAUSE_LIMIT ? line.substring(0, CAUSE_LIMIT) + "…" : line);
  }

  private static ReviewFacts named(String project, ReviewFacts round) {
    return new ReviewFacts(
        round.request(),
        round
            .pipeline()
            .withFailure(
                round.pipeline().failure().isBlank()
                    ? ""
                    : "[" + project + "] " + round.pipeline().failure()),
        round
            .discussion()
            .withThreads(
                round.discussion().threads().stream()
                    .map(thread -> "[" + project + "] " + thread)
                    .toList())
            .withAwaitingReviewer(
                round.discussion().awaitingReviewer().stream()
                    .map(thread -> "[" + project + "] " + thread)
                    .toList()));
  }

  /**
   * Several repositories, ONE round: approved only when every request is, and the pipeline reported
   * as the single worst one, a concatenation reading as "success" while one repository still
   * builds.
   */
  private static ReviewFacts merged(List<ReviewFacts> rounds) {
    if (rounds.size() == ONE_ROUND) {
      return rounds.get(0);
    }
    ReviewFacts worst = worstChecks(rounds);
    return new ReviewFacts(
        new ReviewFacts.Request(
            true,
            rounds.stream().allMatch(round -> round.request().approved()),
            rounds.stream().allMatch(round -> round.request().merged()),
            false,
            longestOpen(rounds)),
        worst.pipeline(),
        new ReviewFacts.Discussion(
            rounds.stream().flatMap(round -> round.discussion().threads().stream()).toList(),
            rounds.stream()
                .flatMap(round -> round.discussion().awaitingReviewer().stream())
                .toList(),
            rounds.stream().flatMap(round -> round.discussion().newestNotes().stream()).toList()));
  }

  /**
   * The OLDEST request: how long the review has been hanging is the longest any of them has waited.
   */
  private static long longestOpen(List<ReviewFacts> rounds) {
    return rounds.stream()
        .mapToLong(round -> round.request().openedAt())
        .filter(opened -> opened > 0)
        .min()
        .orElse(0);
  }

  /**
   * The worst repository's round, ordered by VERDICT rather than by the words: the word the task
   * carries and the failure the agent reads must come off the SAME repository, or the brief quotes
   * a log from a green one.
   */
  private static ReviewFacts worstChecks(List<ReviewFacts> rounds) {
    return rounds.stream()
        .min(Comparator.comparingInt(round -> Pipeline.of(round.pipeline().status()).severity()))
        .orElseThrow();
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
   * {@code project} is the repository whose pipeline the round's checks and failed jobs are; {@code
   * readAt} the head the task had when the read began.
   */
  public record Round(
      String project, String mrUrl, ReviewFacts facts, String tip, Generation readAt)
      implements ReadOutcome {}
}
