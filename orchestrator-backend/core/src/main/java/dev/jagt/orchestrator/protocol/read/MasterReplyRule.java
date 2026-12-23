package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * A rule of the Master's brief that has an outcome, held on the component of the reply it governs:
 * a reply breaking one is refused in the turn, naming that component.
 */
public enum MasterReplyRule {
  FAILURE_ANSWERS_NOT_READY("failure", "a failure answers `not ready` and nothing else"),
  READY_HOLDS_NOTHING_THAT_STOPS(
      "verdict", "`ready` beside a blocking, wrong or unproven finding is `not ready`"),
  QUESTION_ASKS(
      "question", "the verdict `question` carries the one question the human must decide"),
  STOPPING_FINDING_NAMES_ITS_PATTERN(
      "findings", "a blocking, wrong or unproven finding names its pattern in two to four words"),
  UNPROVEN_FINDING_ASKS_TO_SHOW("findings", "an unproven finding is a `show:` request"),
  READY_PREMISE_IS_PROVEN(
      "premises", "every premise a `ready` verdict rests on carries its `provenBy`"),
  PRESS_IS_ONE_MOVE_ID("press", "a press is one move id, never words"),
  NEW_TASK_IS_ONE_LINE("newTask", "a new task is one line");

  private final String component;
  private final String expected;

  MasterReplyRule(String component, String expected) {
    this.component = component;
    this.expected = expected;
  }

  /** The component of {@code Judgement} this rule governs. */
  public String component() {
    return component;
  }

  public Optional<Violation> refusing(Judgement judged) {
    return breaks(judged) ? Optional.of(new Violation(component, expected)) : Optional.empty();
  }

  /** A Master's round, plan and answer are held to the rules; its stop answer has its own form. */
  public static boolean governs(AssistantCallKind kind) {
    return kind.byMaster() && kind != AssistantCallKind.MASTER_STOP;
  }

  public static List<Violation> refusals(Judgement judged) {
    return Arrays.stream(values()).flatMap(rule -> rule.refusing(judged).stream()).toList();
  }

  private boolean breaks(Judgement judged) {
    return switch (this) {
      case FAILURE_ANSWERS_NOT_READY ->
          !judged.failure().isBlank()
              && (judged.verdict() == Verdict.READY || judged.verdict() == Verdict.QUESTION);
      case READY_HOLDS_NOTHING_THAT_STOPS ->
          judged.verdict() == Verdict.READY && judged.findings().stream().anyMatch(Finding::stops);
      case QUESTION_ASKS -> judged.verdict() == Verdict.QUESTION && judged.question().isBlank();
      case STOPPING_FINDING_NAMES_ITS_PATTERN ->
          judged.findings().stream()
              .filter(Finding::stops)
              .anyMatch(finding -> !isWithin(words(finding.pattern()), 2, 4));
      case UNPROVEN_FINDING_ASKS_TO_SHOW ->
          judged.findings().stream()
              .anyMatch(finding ->
                  finding.is(Finding.Severity.UNPROVEN)
                      && !finding.issue().strip().startsWith("show:"));
      case READY_PREMISE_IS_PROVEN ->
          judged.verdict() == Verdict.READY
              && judged.premises().stream().anyMatch(premise -> premise.provenBy().isBlank());
      case PRESS_IS_ONE_MOVE_ID ->
          judged.press() instanceof Press.Move move
              && move.id().codePoints().anyMatch(Character::isWhitespace);
      case NEW_TASK_IS_ONE_LINE -> judged.newTask().strip().lines().count() > 1;
    };
  }

  private static int words(String text) {
    return text.isBlank() ? 0 : text.strip().split("\\s+").length;
  }

  private static boolean isWithin(int count, int least, int most) {
    return count >= least && count <= most;
  }
}
