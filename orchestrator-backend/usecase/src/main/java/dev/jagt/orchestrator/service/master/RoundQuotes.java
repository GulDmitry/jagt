package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.service.UnansweredFindings;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What jagt reads for a Master read once; empty where what the human typed could not be read. */
@Service
@RequiredArgsConstructor
public class RoundQuotes {

  private final RoundFacts facts;
  private final MasterDecisions decisions;
  private final MasterReview reviews;
  private final NamedTickets named;
  private final UnansweredFindings findings;

  Optional<MasterPanel.RoundRead> round(String taskId, TaskState task) {
    return facts
        .humanSaid(task)
        .map(said ->
            new MasterPanel.RoundRead(
                facts.ask(taskId, task),
                facts.diff(task),
                decisions.of(task),
                said,
                facts.notes(task)));
  }

  Optional<MasterPanel.RoundRead> plan(String taskId, TaskState task) {
    return facts
        .humanSaid(task)
        .map(said ->
            new MasterPanel.RoundRead(
                facts.ask(taskId, task), "", decisions.of(task), said, facts.notes(task)));
  }

  Optional<MasterPanel.RoundRead> question(TaskState task) {
    return facts
        .humanSaid(task)
        .map(said -> new MasterPanel.RoundRead("", "", decisions.of(task), said, ""));
  }

  List<NamedTickets.Fact> named(String taskId, String question) {
    return named.of(taskId, question);
  }

  boolean preShipPending(String taskId) {
    return findings.awaiting(taskId).isPresent();
  }

  Optional<List<String>> paths(TaskState task) {
    return facts.paths(task);
  }

  Optional<String> ownDiff(TaskState task) {
    return facts.ownDiff(task);
  }

  /**
   * Digest of the stored texts a round quotes (what the task was opened with, what the human said,
   * the session's notes, the probe results), then {@code :} and the digest of the ticket, blank
   * while no read of it stands. Empty where what the human typed could not be read. The decisions
   * are left out: acting on a verdict records them, so they differ at every hand-back.
   */
  Optional<String> inputs(String taskId, TaskState task) {
    return facts
        .humanSaid(task)
        .map(said ->
            Turn.digestOf(
                    String.join(
                        "\u0000",
                        facts.request(task),
                        String.join("\n", said),
                        facts.notes(task),
                        task.gate().probes().stream()
                            .map(Probe::result)
                            .collect(Collectors.joining("\n"))))
                + ":"
                + facts.ticket(taskId).map(Turn::digestOf).orElse(""));
  }

  /** What one round was asked about, to tell two asks of an unchanged round apart in the log. */
  String fingerprint(TaskState task, String inputs) {
    return Turn.digestOf(
        String.join(
            "\u0000", facts.ownDiff(task).orElse(""), task.standing().report().name(), inputs));
  }

  /** {@code distrust} is why git must not run for the task, blank where it may. */
  String planFingerprint(TaskState task, String inputs, String distrust) {
    return Turn.digestOf(String.join("\u0000", facts.plan(task), inputs, distrust));
  }

  /** A question asked over a plan whose inputs stand as they were comes back the same. */
  boolean planAsked(String taskId, TaskState task) {
    GitTrust trust = task.gate().gitTrust();
    String parked = trust == null || trust.changed() == null ? "" : trust.changed();
    String fingerprint = planFingerprint(task, inputs(taskId, task).orElse(""), parked);
    return reviews
        .stored(task)
        .filter(review -> fingerprint.equals(review.inputs()))
        .filter(review -> MasterReview.Verdict.of(review).kind() == MasterReview.Kind.QUESTION)
        .isPresent();
  }

  /**
   * Why the panel reads: {@code first} where no verdict stands, {@code retry} over the inputs the
   * last verdict read (it was a question or read nothing), else {@code changed}.
   */
  String trigger(TaskState task, String inputs) {
    Optional<String> own = facts.ownDiff(task);
    return reviews
        .stored(task)
        .map(review ->
            own.isPresent() && review.sameRound(task, own.get(), inputs) ? "retry" : "changed")
        .orElse("first");
  }

  /**
   * A verdict, ready or not, still stands while the hand-back's inputs are the ones it read; else
   * it is read again.
   */
  boolean carried(String taskId, TaskState task, String inputs) {
    Optional<String> own = facts.ownDiff(task);
    boolean same =
        own.isPresent()
            && reviews
                .stored(task)
                .filter(review -> review.readsInputsOf(task, own.get(), inputs))
                .filter(
                    review -> MasterReview.Verdict.of(review).kind() != MasterReview.Kind.QUESTION)
                .isPresent();
    return same && reviews.restamp(taskId, task);
  }

  String planFile(TaskState task) {
    return facts.plan(task);
  }
}
