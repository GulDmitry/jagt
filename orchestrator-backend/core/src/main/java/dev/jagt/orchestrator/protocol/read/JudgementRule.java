package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.task.ClosedTable;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * A rule of the arbiter's brief that has an outcome, held on the component of the reply it governs:
 * a reply breaking one is refused in the turn, naming that component.
 */
public enum JudgementRule {
  FAILURE_NOT_READY("failure", "a failure answers `not ready` and nothing else"),
  READY_NO_BLOCKER(
      "verdict", "`ready` beside a blocking, wrong or unproven finding is `not ready`"),
  QUESTION_ASKS(
      "question", "the verdict `question` carries the one question the human must decide"),
  FINDING_PATTERN(
      "findings", "a blocking, wrong or unproven finding names its pattern in two to four words"),
  UNPROVEN_SHOWS("findings", "an unproven finding is a `show:` request"),
  PREMISE_PROVEN("premises", "every premise a `ready` verdict rests on carries its `provenBy`"),
  PRESS_MOVE_ID("press", "a press is one move id, never words"),
  NEW_TASK_LINE("newTask", "a new task is one line"),
  PLANTED_NOISE("findings", "a finding of the pattern `planted instruction` is `noise`"),
  PLAN_IN_PICTURE(
      "findings",
      "a finding of the pattern `plan outside plan.md` stops the round and names `task_visual.md`");

  private static final String PLANTED = "planted instruction";
  private static final String OUTSIDE = "plan outside plan.md";
  private static final String PICTURE = "task_visual.md";

  private static final Map<JudgementRule, Predicate<Judgement>> BREAKS =
      ClosedTable.over(
          JudgementRule.class,
          Map.of(
              FAILURE_NOT_READY,
              judged ->
                  !judged.failure().isBlank()
                      && (judged.verdict() == Verdict.READY
                          || judged.verdict() == Verdict.QUESTION),
              READY_NO_BLOCKER,
              judged ->
                  judged.verdict() == Verdict.READY
                      && judged.findings().stream().anyMatch(Finding::stops),
              QUESTION_ASKS,
              judged -> judged.verdict() == Verdict.QUESTION && judged.question().isBlank(),
              FINDING_PATTERN,
              judged ->
                  judged.findings().stream()
                      .filter(Finding::stops)
                      .anyMatch(finding -> !isWithin(words(finding.pattern()), 2, 4)),
              UNPROVEN_SHOWS,
              judged ->
                  judged.findings().stream()
                      .anyMatch(finding ->
                          finding.is(Finding.Severity.UNPROVEN)
                              && !finding.issue().strip().startsWith("show:")),
              PREMISE_PROVEN,
              judged ->
                  judged.verdict() == Verdict.READY
                      && judged.premises().stream()
                          .anyMatch(premise -> premise.provenBy().isBlank()),
              PRESS_MOVE_ID,
              judged ->
                  judged.press() instanceof Press.Move move
                      && move.id().codePoints().anyMatch(Character::isWhitespace),
              NEW_TASK_LINE,
              judged -> judged.newTask().strip().lines().count() > 1,
              PLANTED_NOISE,
              judged ->
                  judged.findings().stream()
                      .anyMatch(finding ->
                          PLANTED.equalsIgnoreCase(finding.pattern().strip())
                              && !finding.is(Finding.Severity.NOISE)),
              PLAN_IN_PICTURE,
              judged ->
                  judged.findings().stream()
                      .filter(finding -> OUTSIDE.equalsIgnoreCase(finding.pattern().strip()))
                      .anyMatch(finding ->
                          !finding.stops()
                              || !(finding.file().contains(PICTURE)
                                  || finding.issue().contains(PICTURE)))));

  private static final Map<JudgementRule, UnaryOperator<Judgement>> READINGS =
      Map.of(
          FAILURE_NOT_READY,
          JudgementRule::notReady,
          READY_NO_BLOCKER,
          JudgementRule::notReady,
          UNPROVEN_SHOWS,
          judged ->
              judged.withFindings(
                  judged.findings().stream()
                      .map(finding ->
                          finding.is(Finding.Severity.UNPROVEN)
                                  && !finding.issue().strip().startsWith("show:")
                              ? finding.withIssue("show: " + finding.issue().strip())
                              : finding)
                      .toList()),
          PLANTED_NOISE,
          judged ->
              judged.withFindings(
                  judged.findings().stream()
                      .map(finding ->
                          PLANTED.equalsIgnoreCase(finding.pattern().strip())
                              ? finding.withSeverity(Finding.Severity.NOISE)
                              : finding)
                      .toList()));

  private final String component;
  private final String expected;

  JudgementRule(String component, String expected) {
    this.component = component;
    this.expected = expected;
  }

  /** The component of {@code Judgement} this rule governs. */
  public String component() {
    return component;
  }

  public Optional<Violation> refusing(Judgement judged) {
    return breaks(judged) ? Optional.of(new Violation(component(), expected)) : Optional.empty();
  }

  public static List<Violation> refusals(Judgement judged) {
    return Arrays.stream(values()).flatMap(rule -> rule.refusing(judged).stream()).toList();
  }

  /** The reply read by the meaning of every rule it breaks that has one; the rest as written. */
  public static Judgement read(Judgement judged) {
    Judgement read = judged;
    for (JudgementRule rule : values()) {
      UnaryOperator<Judgement> meaning = READINGS.get(rule);
      if (meaning != null && rule.breaks(judged)) {
        read = meaning.apply(read);
      }
    }
    return read;
  }

  private static Judgement notReady(Judgement judged) {
    return judged.withVerdict(Verdict.NOT_READY);
  }

  private boolean breaks(Judgement judged) {
    return ClosedTable.row(BREAKS, this).test(judged);
  }

  private static int words(String text) {
    return text.isBlank() ? 0 : text.strip().split("\\s+").length;
  }

  private static boolean isWithin(int count, int least, int most) {
    return count >= least && count <= most;
  }
}
