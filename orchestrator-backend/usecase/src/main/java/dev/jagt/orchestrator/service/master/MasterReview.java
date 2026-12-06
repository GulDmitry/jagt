package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.text.Blank;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.With;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * What the Master session leaves behind about one task: every role's answer as jagt received it,
 * and the same rendered for a human beside the diff, which nothing reads back. It is the ONE thing
 * the reviewer writes.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterReview {

  public static final String FILE = Artifact.REVIEW.fileName();
  static final String STORED = "master-review.json";

  private final StateService state;

  /** What the reviewer concluded, or empty where it has not written. */
  public Optional<Verdict> of(TaskState task) {
    return stored(task).map(Verdict::of);
  }

  Optional<Review> stored(TaskState task) {
    Path file = storedFile(task);
    if (file == null) {
      return Optional.empty();
    }
    return JagtJson.bytes(file).flatMap(bytes -> verified(task, file, bytes));
  }

  private Optional<Review> verified(TaskState task, Path file, byte[] bytes) {
    if (JagtJson.fingerprint(bytes).equals(task.work().arbiterOrNone().seal())) {
      return JagtJson.parse(file, bytes, Review.class);
    }
    log.atWarn()
        .setMessage("master review not written by jagt")
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("file", file)
        .addKeyValue("cause", "fingerprint differs from the stored one")
        .log();
    return Optional.empty();
  }

  /**
   * False where either file could not be written; the typed record is written last, so it never
   * runs ahead.
   */
  public boolean write(String taskId, TaskState task, Review review, String markdown) {
    Path file = file(task);
    if (file == null) {
      return false;
    }
    try {
      Files.writeString(file, markdown);
    } catch (IOException unwritable) {
      log.atError()
          .setMessage("master review unwritable")
          .addKeyValue("file", file)
          .addKeyValue("cause", unwritable.toString())
          .log();
      return false;
    }
    return store(taskId, task, review);
  }

  /**
   * Makes the stored verdict answer the hand-back in front; false where there was none or it stayed
   * as it was.
   */
  public boolean restamp(String taskId, TaskState task) {
    return stored(task)
        .map(review -> store(taskId, task, review.withRound(task.work().turnOrNone().id())))
        .orElse(false);
  }

  /**
   * Tells the master region what the verdict file says now: the round it answers, or that it is
   * gone or not jagt's, or not a verdict this build can read. A file that could not be read says
   * nothing, so the seal stands.
   */
  public void settle(String taskId, TaskState task) {
    Path file = storedFile(task);
    if (file == null || !Files.isRegularFile(file)) {
      clearSeal(taskId, task);
      return;
    }
    JagtJson.bytes(file).ifPresent(bytes -> reconcile(taskId, task, file, bytes));
  }

  private void reconcile(String taskId, TaskState task, Path file, byte[] bytes) {
    String fingerprint = JagtJson.fingerprint(bytes);
    Master sealed = task.work().arbiterOrNone();
    if (!fingerprint.equals(sealed.seal())) {
      clearSeal(taskId, task);
      return;
    }
    Optional<Review> parsed = JagtJson.parse(file, bytes, Review.class);
    if (parsed.isEmpty()) {
      clearSeal(taskId, task);
      return;
    }
    parsed
        .filter(read -> read.round() != sealed.sealedRound())
        .ifPresent(read ->
            state.reduce(
                taskId,
                (reducer, current) ->
                    sealedAs(current, fingerprint)
                            && current.work().arbiterOrNone().sealedRound() != read.round()
                        ? reducer.arbiterSealed(current, fingerprint, read.round())
                        : current));
  }

  private void clearSeal(String taskId, TaskState task) {
    String held = task.work().arbiterOrNone().seal();
    if (!held.isEmpty()) {
      state.reduce(
          taskId,
          (reducer, current) ->
              current.work().arbiterOrNone().seal().equals(held)
                  ? reducer.arbiterVerdictGone(current)
                  : current);
    }
  }

  private static boolean sealedAs(TaskState task, String fingerprint) {
    return fingerprint.equals(task.work().arbiterOrNone().seal());
  }

  /**
   * The fingerprint is recorded before the file lands, so a reader never meets a verdict without
   * its seal.
   */
  private synchronized boolean store(String taskId, TaskState task, Review review) {
    return JagtJson.serialise(review)
        .map(bytes -> {
          String fingerprint = JagtJson.fingerprint(bytes);
          state.reduce(
              taskId,
              (reducer, current) -> reducer.arbiterSealed(current, fingerprint, review.round()));
          return JagtJson.write(JagtJson.in(String.valueOf(task.worktreePath()), STORED), bytes);
        })
        .orElse(false);
  }

  private static @Nullable Path storedFile(TaskState task) {
    String worktree = Blank.toNull(task.worktreePath());
    return worktree == null ? null : JagtJson.in(worktree, STORED);
  }

  private static @Nullable Path file(TaskState task) {
    String worktree = Blank.toNull(task.worktreePath());
    return worktree == null ? null : Path.of(worktree).resolve(FILE);
  }

  public enum Kind {
    READY,
    NOT_READY,
    QUESTION
  }

  /** One role's answer. */
  public record Read(String role, Judgement judgement) {}

  /**
   * {@code round} names the turn jagt asked about, {@code ownDiff} the task's own diff it read,
   * blank where a role could not read the round; {@code report} is the hand-back's kind and {@code
   * inputs} a digest of the stored texts the round quoted, both null in a review stored before they
   * were kept.
   */
  @With
  public record Review(
      long round,
      String ownDiff,
      @Nullable String report,
      @Nullable String inputs,
      List<Read> reads) {

    static Review of(TaskState task, String ownDiff, String inputs, List<Read> reads) {
      return new Review(
          task.work().turnOrNone().id(), ownDiff, task.standing().report().name(), inputs, reads);
    }

    /**
     * Whether it read what the hand-back in front presents: the same own diff, report kind and
     * quoted texts.
     */
    boolean readsInputsOf(TaskState task, String own, String quoted) {
      return !ownDiff.isBlank() && !quoted.isBlank() && sameRound(task, own, quoted);
    }

    /**
     * {@code quoted} is the texts' digest, then {@code :} and the ticket's, blank while it is
     * unread; an unread ticket is no change, a ticket read where none was is.
     */
    boolean sameRound(TaskState task, String own, String quoted) {
      String[] now = quoted.split(":", 2);
      String[] read = String.valueOf(inputs).split(":", 2);
      String ticketNow = now.length > 1 ? now[1] : "";
      String ticketRead = read.length > 1 ? read[1] : "";
      boolean ticketUnchanged = ticketNow.isEmpty() || ticketNow.equals(ticketRead);
      return ownDiff.equals(own)
          && task.standing().report().name().equals(report)
          && now[0].equals(read[0])
          && ticketUnchanged;
    }
  }

  /** A finding as the round's reader named it, with the role that made it. */
  public record Said(String role, Finding finding) {

    /** Opens a finding asking the session for evidence. */
    static final String SHOW = "show: ";

    public Identity identity() {
      return new Identity(normal(finding.file()), normal(finding.anchor()), normal(finding.kind()));
    }

    /** A request for evidence decides nothing, so no later round is bound by it. */
    public boolean settles() {
      return !finding.is(Finding.Severity.UNPROVEN);
    }

    /**
     * Names the file, anchor and kind, so a later reader can name the same finding the same way.
     */
    public String line() {
      String where = (OneLine.of(finding.file()) + " " + OneLine.of(finding.anchor())).strip();
      String named =
          String.join(
              ", ",
              Stream.of(finding.pattern(), finding.kind())
                  .map(OneLine::of)
                  .filter(part -> part != null && !part.isEmpty())
                  .toList());
      return "- ["
          + role
          + "] "
          + (where.isEmpty() ? "" : where + " — ")
          + (settles() ? "" : SHOW)
          + OneLine.of(finding.issue())
          + (named.isEmpty() ? "" : " (" + named + ")");
    }

    private static String normal(String part) {
      return part.strip().toLowerCase(Locale.ROOT);
    }
  }

  /** What makes a finding the same one in a later round, however it is worded. */
  public record Identity(String file, String anchor, String kind) {}

  /**
   * Ready only where every role found nothing that stops a round; any role's question or failure to
   * read makes it a question, the first of them the one asked; a round no role read is a question
   * too.
   */
  public record Verdict(
      Kind kind,
      List<Said> findings,
      List<Said> advice,
      List<String> questions,
      long round,
      String ownDiff) {

    private static final String NO_ROLE_READ = "No role read the round";
    private static final Finding NAMING_NOTHING =
        new Finding("", "not ready, naming nothing", "", Finding.Severity.BLOCKING.id(), "", "");

    static Verdict of(Review review) {
      List<Said> findings = new ArrayList<>();
      List<Said> advice = new ArrayList<>();
      List<String> questions = new ArrayList<>();
      review.reads().forEach(read -> sort(read, findings, advice, questions));
      if (review.reads().isEmpty()) {
        questions.add(NO_ROLE_READ);
      }
      Kind kind =
          questions.isEmpty() ? findings.isEmpty() ? Kind.READY : Kind.NOT_READY : Kind.QUESTION;
      return new Verdict(kind, findings, advice, questions, review.round(), review.ownDiff());
    }

    private static void sort(
        Read read, List<Said> findings, List<Said> advice, List<String> questions) {
      Judgement said = read.judgement();
      if (!said.failure().isBlank()) {
        questions.add(
            "The " + read.role() + " could not read the round: " + OneLine.of(said.failure()));
        return;
      }
      said.findings().forEach(f -> (f.stops() ? findings : advice).add(new Said(read.role(), f)));
      if (said.verdict() == RoundReviewer.Verdict.QUESTION) {
        questions.add(
            said.question().isBlank()
                ? "The " + read.role() + " asks, naming no question"
                : String.valueOf(OneLine.of(said.question())));
      } else if (said.verdict() != RoundReviewer.Verdict.READY && said.findings().isEmpty()) {
        findings.add(new Said(read.role(), NAMING_NOTHING));
      }
    }

    /**
     * About the turn in front of it, the one jagt asked about, rather than by when it was written.
     */
    public boolean answers(TaskState task) {
      return round == task.work().turnOrNone().id();
    }

    public boolean ready() {
      return kind == Kind.READY;
    }

    public String said() {
      return kind.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    public String question() {
      return questions.isEmpty() ? "" : questions.getFirst();
    }
  }
}
