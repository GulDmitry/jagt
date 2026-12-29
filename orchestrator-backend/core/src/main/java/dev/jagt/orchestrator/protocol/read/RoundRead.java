package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Round;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.protocol.NoCause;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** One role's reading of a review round. */
public final class RoundRead {

  public static final List<String> VERDICTS =
      Arrays.stream(Verdict.values()).filter(v -> v != Verdict.UNREAD).map(Verdict::word).toList();
  public static final List<String> SEVERITIES =
      Arrays.stream(Finding.Severity.values()).map(Finding.Severity::id).toList();
  public static final List<String> KINDS =
      List.of("behaviour", "missing", "scope", "test", "structure");

  public static final Schema SCHEMA = checkerSchema().text("press", null);

  public static final Schema CHECKER_SCHEMA = checkerSchema();

  private static Schema checkerSchema() {
    return Schema.answer()
        .field("failure", "string", Need.REQUIRED, "empty when you could read; never the word none")
        .choice("verdict", VERDICTS, Need.REQUIRED, null)
        .records(
            "findings",
            null,
            List.of("file", "anchor", "kind", "issue", "pattern", "severity"),
            Map.of("severity", SEVERITIES, "kind", KINDS))
        .text("question", null)
        .records("premises", null, List.of("claim", "provenBy"), Map.of())
        .text("newTask", null);
  }

  private RoundRead() {}

  public static Schema schemaFor(Round.Reader reader) {
    return reader == Round.Reader.DECIDER ? SCHEMA : CHECKER_SCHEMA;
  }

  /** {@code UNREAD} where the word is none of {@link #VERDICTS}. */
  public static Verdict verdictOf(String word) {
    return Verdict.ofWord(word);
  }

  /** Blank where the reader wrote that there is no failure, as models write {@code none}. */
  public static String failureOf(String written) {
    return NoCause.orBlank(written);
  }

  /** A blank word is words; any other names the move. */
  public static Press pressOf(String word) {
    return Press.ofId(word);
  }

  /** Empty means the answer can be acted on. */
  public static List<Violation> violations(AssistantCallKind kind, Judgement judged) {
    List<Violation> unread = vocabulary(judged);
    return unread.isEmpty() && kind.heldToReplyRules() ? JudgementRule.refusals(judged) : unread;
  }

  private static List<Violation> vocabulary(Judgement judged) {
    return judged.verdict() == Verdict.UNREAD && judged.failure().isBlank()
        ? List.of(new Violation("verdict", "one of " + String.join(", ", VERDICTS)))
        : List.of();
  }

  /**
   * An answer still refused after its retries is read by its broken rules' meaning, else failed.
   */
  public static Judgement closed(AssistantCallKind kind, Judgement judged) {
    Judgement read = kind.heldToReplyRules() ? JudgementRule.read(judged) : judged;
    List<Violation> unread = violations(kind, read);
    return unread.isEmpty()
        ? read
        : Judgement.failed(
            "the review answer was refused: "
                + String.join("; ", unread.stream().map(Violation::toString).toList()));
  }
}
