package dev.jagt.orchestrator.protocol;

import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/** The wire spelling of what a report means, and the report a spelling claims. */
public final class OutcomeWords {

  public static final String WAIT = "wait";
  public static final String NOT_REPRODUCIBLE = "not_reproducible";
  static final String REPRODUCED = "reproduced";

  private OutcomeWords() {}

  static List<Violation> reproductionViolations(
      @Nullable String outcome, boolean inProgress, @Nullable String message) {
    String word = outcome == null ? "" : normalised(outcome);
    if (!REPRODUCED.equals(word) && !NOT_REPRODUCIBLE.equals(word)) {
      return List.of();
    }
    List<Violation> found = new ArrayList<>();
    if (!inProgress) {
      found.add(new Violation("status", "IN_PROGRESS with " + word));
    }
    if (message == null) {
      found.add(new Violation("message", "required with " + word + ": one line"));
    }
    return found;
  }

  static Optional<Violation> refusedViolation(
      @Nullable String outcome, Map<String, String> refused) {
    String word = outcome == null ? "" : normalised(outcome);
    return Optional.ofNullable(refused.get(word))
        .map(reason -> new Violation("outcome", "not " + word + ": " + reason));
  }

  static Stream<String> of(AgentReport kind) {
    return kind == AgentReport.PLAIN
        ? Stream.of(spelled(kind), "no_plan", REPRODUCED, NOT_REPRODUCIBLE)
        : Stream.of(spelled(kind));
  }

  static String spelled(AgentReport kind) {
    return kind == AgentReport.PLAIN ? "progress" : kind.name().toLowerCase(Locale.ROOT);
  }

  static String spelledAll(Set<AgentReport> kinds) {
    return kinds.stream().map(OutcomeWords::spelled).sorted().collect(Collectors.joining(", "));
  }

  static String normalised(String outcome) {
    return outcome.strip().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
  }

  static AgentReport claimed(@Nullable String outcome) {
    if (outcome == null) {
      return AgentReport.PLAIN;
    }
    return switch (normalised(outcome)) {
      case "question" -> AgentReport.QUESTION;
      case "permission" -> AgentReport.PERMISSION;
      case "no_changes" -> AgentReport.NO_CHANGES;
      case WAIT -> AgentReport.WAIT;
      case null, default -> AgentReport.PLAIN;
    };
  }
}
