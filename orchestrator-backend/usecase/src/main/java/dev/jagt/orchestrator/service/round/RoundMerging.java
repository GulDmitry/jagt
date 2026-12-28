package dev.jagt.orchestrator.service.round;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** The facts of several requests read into one round, and the words a failed read carries. */
public final class RoundMerging {

  private static final int ONE_ROUND = 1;
  private static final int CAUSE_LIMIT = 200;

  private RoundMerging() {}

  static RoundReading.Round round(
      String taskId,
      List<TaskRepo> kept,
      List<ReviewFacts> read,
      List<RoundIds.Read> ids,
      String tip,
      Generation head) {
    List<ReviewFacts> rounds =
        kept.size() == ONE_ROUND
            ? read
            : IntStream.range(0, kept.size())
                .mapToObj(i -> named(Objects.requireNonNull(kept.get(i).project()), read.get(i)))
                .toList();
    return new RoundReading.Round(
        new TaskProject(taskId, checkedProject(kept, rounds)),
        kept.stream().map(TaskRepo::mrUrl).collect(Collectors.joining(", ")),
        merged(rounds),
        mergedIds(kept, ids),
        tip,
        head);
  }

  static String checkedProject(List<TaskRepo> kept, List<ReviewFacts> rounds) {
    return Objects.toString(kept.get(rounds.indexOf(worstChecks(rounds))).project(), "");
  }

  public static String cause(String failure) {
    String line = failure.strip().replaceAll("\\s+", " ");
    return line.isEmpty()
        ? "(cause in the log)"
        : "— " + (line.length() > CAUSE_LIMIT ? line.substring(0, CAUSE_LIMIT) + "…" : line);
  }

  static ReviewFacts named(String project, ReviewFacts round) {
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
  static ReviewFacts merged(List<ReviewFacts> rounds) {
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
            rounds.stream().flatMap(round -> round.discussion().newestNotes().stream()).toList(),
            rounds.stream().mapToInt(round -> round.discussion().omitted()).sum()));
  }

  /**
   * The ids of several repositories as one round, each id told by its project; the heads, where
   * there are several, joined into one.
   */
  static RoundIds mergedIds(List<TaskRepo> kept, List<RoundIds.Read> ids) {
    if (ids.size() == ONE_ROUND) {
      return ids.get(0);
    }
    List<RoundIds.OpenThread> threads = new ArrayList<>();
    List<HostId> jobs = new ArrayList<>();
    List<String> heads = new ArrayList<>();
    for (int i = 0; i < ids.size(); i++) {
      String project = Objects.toString(kept.get(i).project(), "");
      for (RoundIds.OpenThread open : ids.get(i).threads()) {
        threads.add(
            new RoundIds.OpenThread(
                told(project, open.thread()), told(project, open.newestNote())));
      }
      ids.get(i).head().ifPresent(head -> heads.add(project + ":" + head.value()));
      ids.get(i).failingJobs().forEach(job -> jobs.add(told(project, job)));
    }
    return new RoundIds.Read(
        threads,
        heads.isEmpty() ? Optional.empty() : Optional.of(new HostId(String.join(",", heads))),
        jobs);
  }

  private static HostId told(String project, HostId id) {
    return new HostId(project + ":" + id.value());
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
}
