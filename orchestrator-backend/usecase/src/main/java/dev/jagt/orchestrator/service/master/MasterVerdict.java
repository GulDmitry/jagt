package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.TaskState;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Ready only where every role found nothing that stops a round; any role's question or failure to
 * read makes it a question, the first of them the one asked; a round no role read is a question
 * too.
 */
public record MasterVerdict(
    ReviewKind kind,
    List<RoleFinding> findings,
    List<RoleFinding> advice,
    List<String> questions,
    long round,
    String ownDiff) {

  private static final String NO_ROLE_READ = "No role read the round";
  private static final Finding NAMING_NOTHING =
      new Finding("", "not ready, naming nothing", "", Finding.Severity.BLOCKING.id(), "", "");

  static MasterVerdict of(StoredReview review) {
    List<RoleFinding> findings = new ArrayList<>();
    List<RoleFinding> advice = new ArrayList<>();
    List<String> questions = new ArrayList<>();
    review.reads().forEach(read -> sort(read, findings, advice, questions));
    if (review.reads().isEmpty()) {
      questions.add(NO_ROLE_READ);
    }
    ReviewKind kind =
        questions.isEmpty()
            ? findings.isEmpty() ? ReviewKind.READY : ReviewKind.NOT_READY
            : ReviewKind.QUESTION;
    return new MasterVerdict(kind, findings, advice, questions, review.round(), review.ownDiff());
  }

  private static void sort(
      RoleRead read, List<RoleFinding> findings, List<RoleFinding> advice, List<String> questions) {
    Judgement said = read.judgement();
    if (!said.failure().isBlank()) {
      questions.add(
          "The " + read.role() + " could not read the round: " + OneLine.of(said.failure()));
      return;
    }
    said.findings()
        .forEach(f -> (f.stops() ? findings : advice).add(new RoleFinding(read.role(), f)));
    if (said.verdict() == RoundReviewer.Verdict.QUESTION) {
      questions.add(
          said.question().isBlank()
              ? "The " + read.role() + " asks, naming no question"
              : String.valueOf(OneLine.of(said.question())));
    } else if (said.verdict() != RoundReviewer.Verdict.READY && said.findings().isEmpty()) {
      findings.add(new RoleFinding(read.role(), NAMING_NOTHING));
    }
  }

  /**
   * About the turn in front of it, the one jagt asked about, rather than by when it was written.
   */
  public boolean answers(TaskState task) {
    return round == task.work().turnOrNone().id();
  }

  public String said() {
    return kind.name().toLowerCase(Locale.ROOT).replace('_', ' ');
  }

  public String question() {
    return questions.isEmpty() ? "" : questions.getFirst();
  }
}
